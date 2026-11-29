package com.novacamera.s24

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.Preview
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.Quality
import androidx.camera.video.Recorder
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.novacamera.s24.core.ThermalPolicy
import com.novacamera.s24.device.DeviceMonitor
import com.novacamera.s24.settings.NovaSettings
import com.novacamera.s24.settings.HdrOption
import com.novacamera.s24.processing.Signature
import com.novacamera.s24.processing.SignaturePosition
import com.novacamera.s24.processing.SignatureSize
import com.novacamera.s24.settings.VideoQualityOption
import com.novacamera.s24.ui.Nova
import com.novacamera.s24.ui.NovaIconView
import com.novacamera.s24.ui.dp
import com.novacamera.s24.ui.dpi
import java.util.concurrent.Executors

/** Base visual compartilhada pelas telas secundárias (fundo, cabeçalho, áreas seguras). */
abstract class NovaScreen : ComponentActivity() {
    protected lateinit var content: LinearLayout

    protected fun buildScreen(title: String, trailing: View? = null) {
        enableEdgeToEdge()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Nova.BG) }
        val header = FrameLayout(this)
        header.addView(NovaIconView(this, NovaIconView.Icon.CLOSE).apply {
            contentDescription = "Voltar"
            setOnClickListener { finish() }
        }, FrameLayout.LayoutParams(dpi(48), dpi(48), Gravity.START or Gravity.CENTER_VERTICAL).apply { marginStart = dpi(8) })
        header.addView(TextView(this).apply {
            text = title; setTextColor(Nova.TEXT); textSize = 18f; typeface = Nova.MEDIUM
        }, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        trailing?.let { header.addView(it, FrameLayout.LayoutParams(-2, -2, Gravity.END or Gravity.CENTER_VERTICAL).apply { marginEnd = dpi(16) }) }
        root.addView(header, LinearLayout.LayoutParams(-1, dpi(56)))
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(16), dpi(4), dpi(16), dpi(24))
        }
        root.addView(ScrollView(this).apply { addView(content); isFillViewport = true }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
    }
}

/** Configurações agrupadas por tarefa. Cada opção aqui altera um comportamento real. */
class SettingsActivity : NovaScreen() {
    private lateinit var settings: NovaSettings
    private lateinit var monitor: DeviceMonitor
    private var deviceText: TextView? = null
    private var group: LinearLayout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = NovaSettings(this)
        buildScreen("Configurações")
        monitor = DeviceMonitor(this) { h -> deviceText?.text = ThermalPolicy.describe(h) }

        section("Foto")
        switch("Salvar selfie como visualizada", "A foto frontal mantém o mesmo lado da pré-visualização (sem recodificar a imagem).",
            { settings.mirrorFrontPhoto }, { settings.mirrorFrontPhoto = it })
        info("Resolução", "Escolhida por lente no botão de megapixels da barra superior, entre as resoluções que cada câmera " +
            "realmente libera a outros apps. O que o fabricante bloqueia aparece como bloqueado ao tocar no botão.")
        switch("Disparo instantâneo", "Dispara com latência mínima (sem esperar o ajuste de foco/exposição da foto). " +
            "O diagnóstico mostra o atraso medido com e sem, para comparar.", { settings.instantShutter }, { settings.instantShutter = it })
        switch("Grade de composição", null, { settings.grid }, { settings.grid = it })
        switch("Nível do horizonte", "Linha no centro do visor; fica verde quando a foto está reta (retrato ou paisagem).",
            { settings.levelIndicator }, { settings.levelIndicator = it })
        switch("Histograma no Pro", "Distribuição de claros e escuros da prévia, no Pro e no Vídeo Pro.",
            { settings.proHistogram }, { settings.proHistogram = it })
        switch("Alerta de estouro no Pro", "Marca em vermelho as áreas já sem detalhe no claro (céu, lâmpada, janela).",
            { settings.proClipping }, { settings.proClipping = it })
        switch("Realce de foco no foco manual", "Contorna em verde o que está nítido enquanto o foco manual estiver em uso.",
            { settings.focusPeaking }, { settings.focusPeaking = it })
        switch("Som do obturador", null, { settings.shutterSound }, { settings.shutterSound = it })
        switch("Tecla de volume fotografa", "Volume + dispara na hora. Volume −: toque dispara; segure para travar foco e exposição. Também grava vídeo.",
            { settings.volumeKeyShutter }, { settings.volumeKeyShutter = it })

        section("Foto Nova")
        switch("Processamento automático", "Cada foto é analisada com proteções de contraste e textura. O ajuste é " +
            "adaptativo. Fica uma foto pronta na galeria. A comparação Original × Nova é " +
            "opcional: toque e segure na miniatura.", { settings.autoProcess }, { settings.autoProcess = it })
        switch("Guardar originais", "Quando a foto é ajustada, o JPEG original da câmera (sem recompressão) fica em " +
            "Pictures › Nova Camera › Originais. Desligado: a comparação usa uma cópia privada temporária, " +
            "limitada às quatro últimas fotos processadas.", { settings.keepOriginals }, { settings.keepOriginals = it })

        switch("Controles criativos ao vivo", "Tom e temperatura de cor na faixa acima dos modos, aplicados na tela " +
            "e na foto com a mesma conta. Valem nos modos Foto, Retrato, Noturno e Food do motor Nova, em qualquer lente.",
            { settings.liveControls }, { settings.liveControls = it })
        switch("Prévia do desfoque no Retrato", "O desfoque aparece na tela antes da foto, com a intensidade da régua. " +
            "É uma prévia em resolução reduzida; a foto passa pelo processamento completo. Desligue se o aparelho esquentar.",
            { settings.portraitLivePreview }, { settings.portraitLivePreview = it })

        switch("Alta resolução na tele", "No 3× e 5× (Foto e Retrato), junta 8 quadros numa foto 2× maior (~48 MP): mais " +
            "detalhe real no zoom de pinça. Arquivos de 15–20 MB e alguns segundos a mais; segure firme durante a rajada.",
            { settings.teleHighRes }, { settings.teleHighRes = it })
        switch("Ler QR e códigos de barras na Foto", "Lê a própria prévia, sem internet (zxing-cpp). Mostra o conteúdo " +
            "num aviso; nada abre sem você tocar, e o link aparece inteiro antes. Com calor ou economia, lê mais devagar.",
            { settings.qrScan }, { settings.qrScan = it })
        switch("Detectar texto na Foto", "Quando há texto na prévia, aparece o botão T no canto: toque para ler, selecionar " +
            "e copiar as linhas sobre a própria imagem. Sem internet; com calor ou economia, verifica mais devagar.",
            { settings.textSpot }, { settings.textSpot = it })
        switch("Salvar local nas fotos", "Desligado por padrão. Grava a posição do disparo no EXIF (GPS), como a câmera do " +
            "aparelho. A permissão de localização é pedida ao voltar para a câmera; o app continua sem internet. Atenção: " +
            "quem receber a foto vê onde ela foi tirada. Vídeo não leva local.",
            { settings.geoTag }, { settings.geoTag = it })
        switch("Disparo com a palma", "Desligado por padrão. Na Foto e no Retrato, mostre a palma aberta para a câmera " +
            "por menos de 1 s: começa o contador de 3 s (ou o temporizador, se for maior). Serve para selfie e foto de longe. " +
            "Lê a prévia ~4 vezes por segundo, sem internet; com calor ou economia, mais devagar.",
            { settings.palmShutter }, { settings.palmShutter = it })
        switch("Noturno automático na Foto", "Desligado por padrão. No escuro de verdade (tempo longo e ISO alto: na principal a partir de ISO 2400, na tele a partir de 800), " +
            "a Foto usa o motor do Noturno: exposição mais longa por quadro, menos ruído e o tom do Noturno. Segure firme " +
            "por 1–3 s. Nesses casos a Alta resolução não é usada (com ISO alto ela só amplia o ruído).",
            { settings.autoNightPhoto }, { settings.autoNightPhoto = it })
        switch("Noturno: quadros mais longos (teste)", "Desligado por padrão. O Noturno (e o Noturno automático) pode usar quadros até 2× mais longos, com " +
            "ISO menor e menos ruído, quando o aparelho está firme. Segure firme. A Samsung fotografou o ar-condicionado com 1/8 s e ISO 320; a Nova " +
            "usava 1/30 s e ISO 1199.", { settings.nightLongFrames }, { settings.nightLongFrames = it })
        switch("Noturno detalhado (teste)", "Desligado por padrão. Na tele (3×/5×), o Noturno pede ao processador da Samsung menos limpeza de " +
            "ruído em cada quadro (que apaga textura) e junta 12 quadros em vez de 8: a fusão e a IA limpam o ruído. Demora ~1 s a mais; " +
            "segure firme. Compare a mesma cena com a opção ligada e desligada.",
            { settings.nightDetail }, { settings.nightDetail = it })
        switch("Super-resolução no zoom da tele", "Acima do zoom óptico (ex.: 10× na lente 5×), junta 8 quadros feitos na lente " +
            "sem recorte: detalhe real na ampliação, em vez do recorte de um quadro só. A prévia mostra a lente sem recorte " +
            "por um instante durante a rajada.", { settings.superRes }, { settings.superRes = it })
        switch("Perfil Contraste (teste)", "Preto mais firme e mais contraste local, na direção do vivo, iPhone e Pixel. " +
            "Não muda o Noturno. Desligado: tom natural de sempre.", { settings.contrastProfile }, { settings.contrastProfile = it })

        section("Assinatura")
        switch("Assinatura Nova Camera", "\"NOVA CAMERA · Shot on ${Signature.deviceName()}\" no canto da foto final. " +
            "Nunca é aplicada ao original.",
            { settings.signatureEnabled }, { settings.signatureEnabled = it })
        switch("Dados da captura", "Distância focal equivalente, abertura, obturador e ISO gravados pela câmera " +
            "nesta foto (ex.: 24 mm   f/1.7   1/120 s   ISO 50). Dado que a câmera não informa não aparece.",
            { settings.signatureCaptureInfo }, { settings.signatureCaptureInfo = it })
        switch("Também nos vídeos", "Assinatura no arquivo final de Vídeo e Vídeo Pro, inclusive na frontal espelhada. " +
            "Câmera lenta e timelapse não recebem assinatura.", { settings.signatureVideo }, { settings.signatureVideo = it })
        choice("Posição", null, SignaturePosition.entries.map { it.label }, { settings.signaturePosition.ordinal }) {
            settings.signaturePosition = SignaturePosition.entries[it]
        }
        choice("Tamanho", null, SignatureSize.entries.map { it.label }, { settings.signatureSize.ordinal }) {
            settings.signatureSize = SignatureSize.entries[it]
        }
        val opacities = listOf(1f, 0.85f, 0.65f, 0.45f)
        choice("Transparência", null, listOf("Opaca", "Leve", "Média", "Alta"),
            { opacities.indexOfFirst { kotlin.math.abs(it - settings.signatureOpacity) < 0.02f }.coerceAtLeast(0) }) {
            settings.signatureOpacity = opacities[it]
        }

        section("Avançado")
        val aiOk = com.novacamera.s24.processing.NcnnDenoiser.available(this)
        switch("Redução de ruído por IA", if (aiOk)
            "Noturno, Retrato, zoom (a partir de 1,3×, tele 3×/5×/10×) e pouca luz: a foto sai na hora e a IA " +
                "limpa o ruído em segundo plano, pulando o que já está limpo, e troca a mesma foto na galeria " +
                "quando termina (12 MP ~1 min; Alta resolução, alguns minutos). Pausa ao tirar outra foto, com o " +
                "aparelho quente ou em economia de bateria. Compare pelo toque longo na miniatura."
            else "Indisponível nesta versão: o modelo não foi incluído no APK.",
            { settings.aiDenoise && aiOk }, { settings.aiDenoise = it && aiOk })
        choice("HDR da FOTO", "Automático: só captura exposições extras quando a cena tem altas luzes estouradas ou " +
            "sombras profundas, e só funde onde os quadros coincidem. Fabricante: quando disponível nesta câmera.",
            HdrOption.entries.map { it.label }, { settings.hdr.ordinal }) { settings.hdr = HdrOption.entries[it] }
        switch("Retrato do fabricante", "Usa o desfoque da Samsung quando disponível. Ele costuma suavizar a pele; " +
            "o Retrato Nova não suaviza.", { settings.oemPortrait }, { settings.oemPortrait = it })
        switch("Noturno do fabricante", "Usa a Noite da Samsung quando disponível, em vez da fusão própria.",
            { settings.oemNight }, { settings.oemNight = it })

        section("Vídeo")
        choice("Qualidade", "Aplicada se a câmera suportar; caso contrário usa a próxima disponível.",
            VideoQualityOption.entries.map { it.label }, { settings.videoQuality.ordinal }) {
            settings.videoQuality = VideoQualityOption.entries[it]
        }
        choice("Quadros por segundo", "60 fps só é usado quando a câmera aceita a combinação escolhida.",
            listOf("30 fps", "60 fps"), { if (settings.videoFps == 60) 1 else 0 }) { settings.videoFps = if (it == 1) 60 else 30 }
        switch("Quadros automáticos com pouca luz", "A 30 ou 60 fps, no escuro o vídeo pode cair até 15 fps para não escurecer (tele 3×, 5× e 10×). Com luz boa continua no fps escolhido. 24 fps fica fixo.",
            { settings.videoAutoFps }, { settings.videoAutoFps = it })
        if (settings.videoHdrSeen) switch("Vídeo HDR (HLG 10 bits)", "A câmera anunciou HDR. Mais brilho e cor em telas HDR; " +
            "em apps/telas sem HDR pode parecer apagado. Sem assinatura no vídeo enquanto ligado. Também no painel de ferramentas do Vídeo.",
            { settings.videoHdr }, { settings.videoHdr = it })
        switch("Vídeo cinematográfico no Retrato", "Experimental, frontal/traseira: no Retrato, segure ou arraste o obturador à direita. " +
            "Perfil separado Full HD/30, sem EIS, confirmado antes do primeiro uso; não altera as configurações do Vídeo normal. " +
            "Profundidade na prévia e no MP4 exige máscara atual; calor ou perda podem pausar o efeito com aviso.",
            { settings.cinematicVideo }, { settings.cinematicVideo = it })
        switch("Estabilização", "Usa a estabilização anunciada pela câmera (pode recortar levemente as bordas).",
            { settings.videoStabilization }, { settings.videoStabilization = it })
        switch("Espelhar vídeo da câmera frontal", "Grava como na pré-visualização. Desative para gravar textos legíveis.",
            { settings.mirrorFrontVideo }, { settings.mirrorFrontVideo = it })
        switch("Gravar áudio", "Sem permissão do microfone, o vídeo é gravado sem som e o app avisa.",
            { settings.recordAudio }, { settings.recordAudio = it })
        val tlMax = com.novacamera.s24.core.TimelapsePlan.MAX_DURATIONS_S
        choice("Duração do timelapse", "A captura para sozinha após o tempo escolhido. O intervalo entre quadros " +
            "fica no botão da barra superior do modo Timelapse.",
            listOf("Até parar", "1 minuto", "5 minutos", "15 minutos", "30 minutos"),
            { tlMax.indexOf(settings.timelapseMaxSeconds).takeIf { it >= 0 } ?: 0 }) { settings.timelapseMaxSeconds = tlMax[it] }
        switch("Exposição estável no zoom", "Sem ponto escolhido, o vídeo mede a exposição pelo centro: ao aproximar, " +
            "áreas claras que saem do quadro não fazem a imagem saltar de brilho.",
            { settings.videoCenterMetering }, { settings.videoCenterMetering = it })

        section("Foco e exposição")
        switch("Acompanhar assunto", "Experimental: toque em pessoa ou objeto com textura no Vídeo/Vídeo Pro ou Retrato Nova. " +
            "Acompanha pequenos movimentos e prioriza AF/AE onde a lente permite; na perda volta ao automático. " +
            "Toque longo continua bloqueando foco. Desative para usar só foco por toque e comparar consumo.",
            { settings.videoSubjectTracking }, { settings.videoSubjectTracking = it })
        switch("Contraluz automática", "Com janela, céu ou lâmpada no quadro, o centro é clareado (até +1,5 EV) em vez de " +
            "a câmera escurecer tudo. Sai sozinha ao ajustar a exposição, tocar para medir ou travar AE.",
            { settings.autoBacklight }, { settings.autoBacklight = it })
        switch("Priorizar rostos", "Quando a câmera suporta, foco e exposição favorecem rostos. Um toque no visor sempre prevalece.",
            { settings.facePriority }, { settings.facePriority = it })
        switch("Contorno ao tocar", "Ao tocar num assunto, desenha o contorno dele por um instante (modelo MagicTouch, no aparelho, " +
            "um cálculo por toque). Objetos pequenos ou distantes não recebem contorno.", { settings.tapContour }, { settings.tapContour = it })
        switch("Mostrar rostos", "Marca discretamente os rostos que o próprio sensor detectou. Só aparece o que a câmera confirmou.",
            { settings.showFaces }, { settings.showFaces = it })
        val holds = listOf(4, 8, 0)
        choice("Manter foco por toque", "Depois disso o foco volta a acompanhar o assunto; a exposição escolhida é preservada.",
            listOf("4 segundos", "8 segundos", "Até novo toque"), { holds.indexOf(settings.tapFocusHoldSeconds).takeIf { it >= 0 } ?: 0 }) {
            settings.tapFocusHoldSeconds = holds[it]
        }
        switch("Travar balanço de branco com AE/AF", "No toque longo, também fixa as cores.",
            { settings.lockWhiteBalanceWithAeAf }, { settings.lockWhiteBalanceWithAeAf = it })

        section("Energia e temperatura")
        val idle = listOf(60, 120, 300, 0)
        choice("Pausar câmera sem uso", "Desliga o sensor após o tempo escolhido, fora de gravações.",
            listOf("1 minuto", "2 minutos", "5 minutos", "Nunca"), { idle.indexOf(settings.idleTimeoutSeconds).takeIf { it >= 0 } ?: 1 }) {
            settings.idleTimeoutSeconds = idle[it]
        }
        deviceText = info("Estado do aparelho", ThermalPolicy.describe(monitor.current))

        section("Interface")
        switch("Retorno tátil", null, { settings.haptics }, { settings.haptics = it })

        section("Diagnóstico e privacidade")
        action("Relatório técnico da câmera", "Lentes, extensões do fabricante e limites reais deste aparelho. Compartilhamento só manual.") {
            startActivity(Intent(this, DiagnosticsActivity::class.java))
        }
        switch("Guardar quadros das rajadas (testes)", "Cada rajada (tele, Noturno, HDR) também salva os quadros " +
            "originais em Pictures › Nova Camera › Rajadas; no Pro com RAW, o disparo vira uma rajada de 6 RAW. Ocupa muito espaço: " +
            "use só para testes de qualidade e desligue depois.", { settings.collectBursts }, { settings.collectBursts = it })
        info("Privacidade", "Sem internet, conta, anúncios ou telemetria. Fotos e vídeos ficam no aparelho (Pictures/Movies › Nova Camera).")
        info("Processamento local", "Fusão, tons, retrato, profundidade e redução de ruído rodam no aparelho, com modelos " +
            "embutidos no app. Sem permissão de internet: nada é baixado nem enviado.")
        info("Licenças de terceiros", "CameraX/AndroidX, MediaPipe e seu modelo de segmentação, Depth Anything V2 Small " +
            "(Apache-2.0); ncnn (BSD-3-Clause); NAFNet (MIT); libjpeg-turbo (IJG/BSD). O Nova Camera é software livre (GPL-3.0).")
        info("Versão", BuildConfigInfo.version(this))
    }

    override fun onStart() { super.onStart(); monitor.start() }
    override fun onStop() { monitor.stop(); super.onStop() }

    // ---------------------------------------------------------------- construtores de linhas

    private fun section(title: String) {
        content.addView(TextView(this).apply {
            text = title.uppercase()
            setTextColor(Nova.ACCENT); textSize = 11.5f; typeface = Nova.MEDIUM; letterSpacing = 0.1f
            setPadding(dpi(6), dpi(22), 0, dpi(8))
        })
        group = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Nova.pill(Nova.SURFACE, dp(18f))
            setPadding(0, dpi(4), 0, dpi(4))
        }
        content.addView(group)
    }

    private fun row(title: String, subtitle: String?, trailing: View?): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(16), dpi(12), dpi(12), dpi(12))
            minimumHeight = dpi(56)
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(this).apply { text = title; setTextColor(Nova.TEXT); textSize = 15.5f })
        subtitle?.let {
            texts.addView(TextView(this).apply {
                text = it; setTextColor(Nova.TEXT_MUTED); textSize = 12.5f; setLineSpacing(0f, 1.1f)
                setPadding(0, dpi(3), 0, 0)
            })
        }
        row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        trailing?.let { row.addView(it, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dpi(12) }) }
        group?.addView(row)
        return row
    }

    private fun switch(title: String, subtitle: String?, get: () -> Boolean, set: (Boolean) -> Unit) {
        val sw = Switch(this).apply {
            isChecked = get()
            setOnCheckedChangeListener { _, v -> set(v) }
            contentDescription = title
        }
        row(title, subtitle, sw).setOnClickListener { sw.toggle() }
    }

    private fun choice(title: String, subtitle: String?, options: List<String>, current: () -> Int, set: (Int) -> Unit) {
        val value = TextView(this).apply { setTextColor(Nova.ACCENT_SOFT); textSize = 14f; typeface = Nova.MEDIUM; text = options[current()] }
        row(title, subtitle, value).setOnClickListener {
            AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(title)
                .setSingleChoiceItems(options.toTypedArray(), current()) { d, which ->
                    set(which); value.text = options[which]; d.dismiss()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }

    private fun action(title: String, subtitle: String?, onClick: () -> Unit) {
        val arrow = TextView(this).apply { text = "›"; setTextColor(Nova.TEXT_MUTED); textSize = 22f }
        row(title, subtitle, arrow).setOnClickListener { onClick() }
    }

    private fun info(title: String, text: String): TextView {
        val r = row(title, text, null)
        val texts = r.getChildAt(0) as LinearLayout
        return texts.getChildAt(1) as TextView
    }
}

/** Relatório técnico: Camera2 + visão do CameraX (extensões, vídeo) + estado térmico. */
class DiagnosticsActivity : NovaScreen() {
    private val io = Executors.newSingleThreadExecutor()
    private var report = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val share = TextView(this).apply {
            text = "Compartilhar"; setTextColor(Nova.ACCENT_SOFT); textSize = 14f; typeface = Nova.MEDIUM
            setPadding(dpi(8), dpi(8), dpi(8), dpi(8))
            setOnClickListener { shareReport() }
        }
        buildScreen("Diagnóstico", share)
        val body = TextView(this).apply {
            text = "Coletando informações…"
            setTextColor(Nova.TEXT); textSize = 12.5f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setLineSpacing(0f, 1.15f)
        }
        content.addView(body)
        val heat = DeviceMonitor(this) {}
        heat.start()
        val heatText = ThermalPolicy.describe(heat.current) + (heat.headroom()?.let { "\nMargem térmica prevista (10 s): %.2f".format(it) } ?: "")
        heat.stop()

        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = runCatching { future.get() }.getOrNull()
            val extFuture = provider?.let { ExtensionsManager.getInstanceAsync(this, it) }
            val build = { ext: ExtensionsManager? ->
                io.execute {
                    val extra = buildString {
                        appendLine("── Energia")
                        appendLine(heatText)
                        appendLine("\n── Visão do CameraX (o que a Nova Camera usa)")
                        if (provider != null) cameraXSummary(provider, ext)
                        else appendLine("CameraX indisponível")
                    }
                    val text = CameraDiagnostics.createReport(this, extra) + "\n── Registro de zoom desta sessão\n" +
                        synchronized(com.novacamera.s24.camera.NovaCamera.telemetry) { com.novacamera.s24.camera.NovaCamera.telemetry.report() }
                    runOnUiThread { report = text; body.text = text }
                }
            }
            if (extFuture == null) build(null)
            else extFuture.addListener({ build(runCatching { extFuture.get() }.getOrNull()) }, ContextCompat.getMainExecutor(this))
        }, ContextCompat.getMainExecutor(this))
    }

    private fun StringBuilder.cameraXSummary(provider: ProcessCameraProvider, ext: ExtensionsManager?) {
        listOf("Traseira" to CameraSelector.DEFAULT_BACK_CAMERA, "Frontal" to CameraSelector.DEFAULT_FRONT_CAMERA).forEach { (label, sel) ->
            val info = runCatching { provider.getCameraInfo(sel) }.getOrNull() ?: run { appendLine("$label: ausente"); return@forEach }
            appendLine("$label padrão:")
            val names = listOf("Retrato (BOKEH)" to ExtensionMode.BOKEH, "HDR" to ExtensionMode.HDR, "Noite" to ExtensionMode.NIGHT,
                "Auto" to ExtensionMode.AUTO, "Retoque" to ExtensionMode.FACE_RETOUCH)
            appendLine("  Extensões OEM via CameraX: " + if (ext == null) "biblioteca do fabricante ausente"
                else names.joinToString { (n, m) -> "$n=" + (if (runCatching { ext.isExtensionAvailable(sel, m) }.getOrDefault(false)) "sim" else "não") })
            val video = runCatching { Recorder.getVideoCapabilities(info) }.getOrNull()
            val qualities = video?.getSupportedQualities(DynamicRange.SDR).orEmpty().map {
                when (it) { Quality.UHD -> "4K"; Quality.FHD -> "FHD"; Quality.HD -> "HD"; Quality.SD -> "SD"; else -> it.toString() }
            }
            appendLine("  Vídeo SDR: ${qualities.joinToString().ifEmpty { "?" }} · estabilização de vídeo: ${video?.isStabilizationSupported}" +
                " · de pré-visualização: ${runCatching { Preview.getPreviewCapabilities(info).isStabilizationSupported }.getOrNull()}")
            appendLine("  Faixas de fps (CameraX): ${info.supportedFrameRateRanges.joinToString()}")
            appendLine("  Combinações de vídeo (consulta oficial do CameraX): ${videoCombos(info)}")
            appendLine("  Maior gravação anunciada a apps (Camera2): ${maxRecorderSize(info)}")
            appendLine("  Zoom: ${info.zoomState.value?.let { "${it.minZoomRatio}–${it.maxZoomRatio}" } ?: "(lido ao abrir a câmera)"}")
        }
        val all = provider.availableCameraInfos
        appendLine("Câmeras acessíveis ao CameraX: ${all.size}")
        appendLine(com.novacamera.s24.gpuVideoSupport())
    }

    /**
     * O aparelho responde se a combinação é garantida (CameraX 1.5+, feature groups). Só consulta; nada é
     * vinculado. "não" aqui é a resposta definitiva para 4K60 neste app.
     */
    private fun videoCombos(info: androidx.camera.core.CameraInfo): String = runCatching {
        val preview = Preview.Builder().build()
        val video = androidx.camera.video.VideoCapture.withOutput(Recorder.Builder().build())
        fun ask(vararg f: androidx.camera.core.featuregroup.GroupableFeature) = runCatching {
            info.isSessionConfigSupported(androidx.camera.core.SessionConfig.Builder(preview, video).setRequiredFeatureGroup(*f).build())
        }.fold({ if (it) "sim" else "não" }, { "erro ${it.javaClass.simpleName}" })
        val g = androidx.camera.video.GroupableFeatures
        val f = androidx.camera.core.featuregroup.GroupableFeature
        "4K/60=${ask(g.UHD_RECORDING, f.FPS_60)} · 4K/60 HLG=${ask(g.UHD_RECORDING, f.FPS_60, f.HDR_HLG10)} · " +
            "4K/30 HLG=${ask(g.UHD_RECORDING, f.HDR_HLG10)} · FHD/60=${ask(g.FHD_RECORDING, f.FPS_60)}"
    }.getOrElse { "consulta indisponível (${it.javaClass.simpleName})" }

    @androidx.annotation.OptIn(androidx.camera.camera2.interop.ExperimentalCamera2Interop::class)
    private fun maxRecorderSize(info: androidx.camera.core.CameraInfo): String = runCatching {
        val map = androidx.camera.camera2.interop.Camera2CameraInfo.from(info)
            .getCameraCharacteristic(android.hardware.camera2.CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val s = map?.getOutputSizes(android.media.MediaRecorder::class.java)?.maxByOrNull { it.width.toLong() * it.height } ?: return@runCatching "?"
        "${s.width}×${s.height} · 8K (7680×4320): " + if (s.width.toLong() * s.height >= 7680L * 4320) "anunciado" else "não anunciado para apps de terceiros"
    }.getOrElse { "?" }

    private fun shareReport() {
        if (report.isEmpty()) return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Nova Camera — relatório técnico")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        startActivity(Intent.createChooser(send, "Compartilhar diagnóstico"))
    }

    override fun onDestroy() { io.shutdown(); super.onDestroy() }
}


