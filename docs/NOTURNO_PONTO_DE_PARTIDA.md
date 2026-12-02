# Nova Camera — Noturno e detalhe: estado real, evidências e opções (01/12/2026)

Documento para quem for atacar o problema por outro caminho. Tudo aqui vem dos Diagnósticos, das fotos e do código do repositório. O que não foi verificado está marcado como **hipótese** ou **não verificado**.

## 1. Objetivo do dono

Chegar perto da câmera nativa do Galaxy S24 Ultra (e do iPhone 15 Pro) no **Noturno** e em **tele 5×/10×**, principalmente em **detalhe e textura**, no pós-processamento. A lente alvo é a tele 5× (ID físico 7, f/3.4, 12 MP).

## 2. Estado do app

- Versão 0.38.8 (build 141), branch `ccr-7443eaac-tqygyg`, commit `bf23861`.
- Captura: **CameraX + JPEG** (`ImageCapture`), rajada de 3 a 12 quadros no Noturno. Fusão em **JPEG** no próprio app (alinhamento, fusão temporal, tom, cor).
- Existe RAW só no modo Pro (DNG + JPEG), **não** no Noturno.
- IA (ncnn + Vulkan): NAFNet (redução de ruído) e Real-ESRGAN compacto (detalhe, com checagem de consistência por bloco).

## 3. O que funciona (evidência)

- **Com luz**, o Noturno 5× sai nítido, com cor correta, letras legíveis e QR legível (foto das 10h31 de 01/12).
- Foco: com o AF contínuo já focado, a rajada mantém o foco (`AF solicitado HOLD`, 0,55 D mantido em 5× e 10×).
- Camera2 da prévia chega ao Diagnóstico (lente física 7 confirmada). ISO 2056 e 41,6 ms **batem** com o EXIF.
- Alinhamento e fusão rodam sem falha (12/12 e 8/8 quadros usados).

## 4. Problemas abertos

| # | Sintoma | Evidência | Causa | Certeza |
|---|---|---|---|---|
| 1 | Pouco detalhe/textura vs. Samsung e iPhone | Foto lado a lado (01/12): madeira e letras da Samsung bem mais ricas | JPEG de cada quadro já passou pela redução de ruído do ISP; fusão em JPEG não recupera. Nos testes, a NR mínima (opção "Noturno detalhado") melhorou | Média. Falta RAW para provar |
| 2 | Retângulos pretos e mosaico verde/magenta em áreas escuras (foto Nova de 01/12) | Alinhados a blocos de 256 px da IA | IA forçada sem pular blocos limpos desde a 0.38.3 (regressão minha). Guarda por bloco na 0.38.8 | **Hipótese**, não confirmada |
| 3 | Foto mole no escuro a 5× | `AE=41 ms`, limite de tremido `12 ms`, giroscópio 0,050 rad/s; `AF=3` (varrendo) nos 3 quadros | Tremido (quadro do AE ~3,5× acima do limite) e/ou foco varrendo | Média; falta teste apoiado |
| 4 | Prévia quase preta a 5× no escuro | Vídeo de tela de 30/11 | Hipótese: f/3.4 + exposição curta. 0.38.2 (fps 15–30) e 0.38.6 (+1,5 EV na prévia) tentaram | **Não verificado** |
| 5 | Cor varia entre disparos da mesma cena | R/G de referência 1,14 e 0,88 | AWB instável entre disparos | Média |
| 6 | IA bloqueada com o aparelho a 41 °C (térmico 2), bateria baixa | Diagnósticos 0.38.2 e 0.38.4 | Regra de calor (`DenoisePolicy.allowed`) | Alta |
| 7 | Foto de 48 MP ficou com `IS_PENDING=1` | `entrada existe (5373 KB, pendente=1)` | Liberação da entrada não conferida | Alta; corrigido na 0.38.5, não verificado |

## 5. Limites que não dependem de código

- Apps de terceiros recebem no máximo **12,5 MP** por lente (JPEG, YUV e RAW). Sem 50/200 MP.
- O app **não** recebe os dados do ISP nem da fusão da Samsung. O pipeline da Samsung é fechado; só há descrições de marketing.
- RAW_SENSOR existe na lente 7 (4080×3060). ISO analógico máximo da lente 7: 256.
- Limite físico de tremido: a 5× a mão, o planejador (`NightExposure`) calcula ~12–40 ms por quadro. Quadro mais longo borra. Só alonga com o aparelho apoiado (giroscópio < 0,012 rad/s).
- CameraX não entrega o `TotalCaptureResult` do quadro STILL_CAPTURE (só o da prévia). Obtê-lo de verdade exige Camera2 direto.

## 6. Caminhos possíveis para ganhar detalhe

| Caminho | Ganho esperado | Custo / risco |
|---|---|---|
| **A. Fusão em RAW** (estilo HDR+: alinhamento por blocos, fusão robusta, depois demosaico, tom e cor) | O maior. Evita a NR do ISP por quadro | Projeto grande: captura Camera2 direto, memória (centenas de MB), tempo, demosaico próprio, o tom aprovado muda. O RAW da tele precisa ser verificado num arquivo real |
| **B. Extensão NIGHT da Samsung** (`ExtensionMode.NIGHT`, CameraX) | Resultado próximo ao nativo, esforço baixo | Caixa-preta: a foto deixa de ser "da Nova"; restrições de zoom/lente; combinações incertas |
| **C. Só IA** (NAFNet / Real-ESRGAN / modelos para NPU) | Limpa grão; super-resolução gera detalhe plausível | Não recupera o que não está nos quadros; risco de textura inventada (letras deformadas); calor; lento (~0,4 s por bloco de 256 px na GPU) |
| **D. Realce clássico** (já na 0.38.7 para o Noturno ≥ 2,5×) | Pequeno | Só realça o que existe |
| **E. Quadros mais curtos e mais numerosos** (tremido) | Foto menos borrada na mão | Menos luz por quadro; mais ruído; precisa de mais quadros |

## 7. Perguntas objetivas para quem for pesquisar

1. O DNG da lente 7 (5×), capturado em rajada via Camera2 no S24 Ultra, vem com NR do ISP aplicada? Há metadados confiáveis (ruído, curva de tom, matriz de cor)?
2. Existe implementação **MIT/Apache/GPL-3.0-compatível** de fusão em RAW (alinhamento + merge) para Android/ncnn/Vulkan que caiba em ~12 MP? (O Nova é GPL-3.0-or-later. Referência já listada: HDR+ de Brooks, MIT, Halide.)
3. `ExtensionMode.NIGHT` do S24 Ultra aceita zoom 5× e lente tele? O resultado fica fora do pipeline do app?
4. Qual método de **estimativa de ruído** enxerga o grão manchado da fusão? O estimador atual (mediana do laplaciano) não enxerga: σ = 0,3 numa foto com grão visível.
5. Alternativa ao NAFNet (SIDD) treinada em ruído de fusão multiquadro, em ncnn/INT8, que não gere blocos inválidos em áreas escuras?
6. Como evitar a varredura de AF durante a rajada no escuro com a tele a f/3.4?

## 8. Protocolo de teste (para o dono)

1. Aparelho **frio** (térmico 0), bateria > 20%, parado alguns minutos.
2. Noturno 5×, mesma cena (mesa com spray e giz). Uma foto na mão e uma **apoiada**.
3. Se a IA aparecer: foto antes e depois (botão "Comparar com o original").
4. Enviar a foto e o **Diagnóstico**. Linhas a olhar: `AF solicitado`, `tremido: limite=… ms`, `Camera2 ISO/exposição`, relatório da IA (`saída inválida descartada=N`), `galeria conferida`.

## 9. Arquivos-chave

- `camera/NovaCamera.kt` — captura, plano do Noturno, foco, prévia (+EV).
- `core/NightExposure.kt` — plano de exposição e limite de tremido.
- `core/FocusPolicy.kt`, `core/NightLensPolicy.kt` — foco antes da rajada e lente fixada.
- `processing/Engine.kt`, `processing/ProcessingQueue.kt` — alinhamento, fusão, acabamento, fila de IA.
- `processing/NcnnDenoiser.kt`, `processing/DetailRestorer.kt`, `core/imaging/TileGuard.kt` — IA e proteção por bloco.
- `core/imaging/AiQuality.kt`, `core/imaging/TileNoise.kt` — medida de ruído e decisão "foto limpa".
- `processing/MediaWriter.kt` — salvamento e conferência na galeria.
- `docs/STATUS.md` — histórico por versão (0.37.x e 0.38.x trazem as evidências); `docs/OPEN_SOURCE.md` — licenças.

## 10. Meus limites nesta sessão

- Não rodo o app nem a IA aqui; só testes unitários e o build no CI. **Nenhuma** das versões 0.38.x foi confirmada no aparelho por mim.
- Várias causas acima são hipóteses. A melhor coisa que o dono pode me mandar é a foto mais o Diagnóstico de cada teste.
