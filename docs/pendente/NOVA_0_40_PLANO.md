# Nova Camera 0.40.0 — plano guardado (pedido do dono, 01/12/2026)

**Estado:** só guardado. Nada aqui foi implementado. O dono vai testar a 0.38.9, mandar as fotos e o Diagnóstico e, **depois**, pedir a execução. A versão seguinte à 0.38.9 será a **0.40.0** (a "atualização do visual do aplicativo"). O dono também vai mandar outra pendência que eu não fiz ("tem uma parada que você não fez").

## Pedido (texto do dono, sem alterações)

Quero evoluir o pipeline de pós-processamento com IA do Nova Camera (alvo principal: Galaxy S24 Ultra / Snapdragon, tele 5× ID 7 e zoom 10×) para atuar de forma inteligente e consistente em TODOS os modos da câmera — Noturno, Foto normal, Retrato e Modo Pro — além de oferecer reconstrução de detalhes no zoom pós-captura (gesto de pinça na galeria interna).

Implemente as melhorias abaixo de forma modular, mantendo os testes unitários passando e preservando fallbacks seguros:

1. Política Global de IA ("Ativa por padrão, exceto quando já nítida e limpa") — `core/imaging/AiQuality.kt`, `core/imaging/TileNoise.kt` e `processing/Engine.kt`:
   - Substitua a dispensa baseada em métrica única (Laplaciano) por uma avaliação dupla: energia real de bordas (nitidez) + ruído de luminância e crominância em áreas lisas/sombras.
   - Só pule a IA automaticamente quando a imagem tiver alta nitidez E baixo ruído, e NÃO estiver em Noturno, zoom >= 2.0× ou ISO alto.
   - Registre no Diagnóstico os valores medidos (nitidez, ruído luma/croma, modo, zoom) que justificaram executar ou dispensar a IA.

2. Regras por Modo de Captura — `camera/NovaCamera.kt`, `core/FocusPolicy.kt` e `processing/Engine.kt`:
   - **Noturno:** Conclua e trave o foco (`HOLD`) antes de iniciar a rajada em 5×/10× (evitando varredura `AF=3` no escuro, com fallback seguro para o último foco válido) e aplique limpeza de ruído antes da reconstrução de detalhe.
   - **Foto Normal:** Aplique fusão rápida + passe leve de microtextura/nitidez controlado por bordas, evitando aspecto "pintado/aquarela" em cenas já bem iluminadas.
   - **Retrato:** Integre a máscara de profundidade/sujeito ao pós-processamento neural para refinar nitidez e textura apenas no sujeito (rosto, olhos, cabelo, roupas), sem amplificar ruído no fundo desfocado (bokeh).
   - **Modo Pro:** Aproveite que o modo Pro já captura RAW/DNG + JPEG para alimentar o pipeline de acabamento/IA com a fonte de maior faixa dinâmica e detalhe antes da compressão final, mantendo total fidelidade aos controles manuais de ISO, obturador e balanço de branco sem a redução de ruído agressiva do ISP.

3. Restauração Neural em Duas Etapas + Blindagem de Blocos Escuros — `processing/NcnnDenoiser.kt`, `processing/DetailRestorer.kt` e `core/imaging/TileGuard.kt`:
   - Separe a limpeza de ruído (NAFNet) da reconstrução estrutural de detalhe (Real-ESRGAN compacto / SR), combinando o resultado com uma máscara de gradiente/bordas (força maior em letras, madeira, tecidos e contornos; suavidade preservada em sombras e áreas planas).
   - No `TileGuard`, garanta sobreposição (overlap) e blend suave entre blocos, detecte valores inválidos (`NaN`/`Inf`) ou desvios anômalos de cor (mosaico verde/magenta) em áreas escuras e faça fallback limpo para o bloco correspondente da imagem fundida base — nunca deixando retângulos pretos.

4. Fila Contínua + Super-Resolução sob Demanda no Efeito Pinça — `processing/ProcessingQueue.kt` e UI da Galeria Interna / Painel de Processamento:
   - Salve a imagem fundida base imediatamente na galeria interna e processe a IA em fila assíncrona sem travar novos disparos, exibindo status real no painel de processamento e na galeria (em fila, processando, concluída ou motivo de pausa) junto ao botão de comparação antes/depois.
   - Adicione Super-Resolução sob demanda (ROI) na galeria interna: quando o usuário fizer gesto de pinça para ampliar uma foto (especialmente capturas 5×/10×), execute o refinamento neural apenas no recorte visível da tela para entregar detalhes nítidos rapidamente sem precisar processar 48 MP na imagem inteira.

5. Ritmo Térmico Adaptativo e Abstração para NPU — `processing/ProcessingQueue.kt` e `processing/NcnnDenoiser.kt`:
   - Em estado térmico moderado (~40–41 °C), desacelere a fila em segundo plano (1 job por vez e pequenas pausas entre lotes de blocos) em vez de cancelar toda a IA.
   - Mantenha a interface do executor neural desacoplada para facilitar a adição futura de backend LiteRT + Qualcomm QNN Delegate (NPU Hexagon) ao lado do `ncnn + Vulkan`.

Ao final, liste exatamente o que foi alterado em cada arquivo, quais novos indicadores aparecem no Diagnóstico e no painel de processamento, e o roteiro de teste para validar Noturno, Foto, Retrato, Pro e o zoom na galeria.

## Notas minhas (Claude) — o que já existe e o que é risco

Escrito antes de implementar, para o dono decidir.

| Ponto | Já existe | Risco / dúvida |
|---|---|---|
| 1. Política global | `AiQuality.strengthFor`, `TileNoise.sigmaMulti` (0.38.9), agregação só de blocos claros, relatório `IA dispensada…` | Medir **nitidez** (energia de bordas) já existe (`edgeEnergy`), mas ela serve para validar depois da IA, não para decidir antes. "Ruído de croma" nas fotos do dono é muito pequeno (0,1–0,4); a decisão deve se apoiar em luminância |
| 2. Noturno | Foco `HOLD` e foco de reserva (0.38.2 e 0.38.9) | Já feito; falta confirmar no aparelho |
| 2. Foto | Etapa `acabamento/detalhes` (microtextura com portão de ruído) | Já há. O aspecto "pintado" vem da IA, não do realce |
| 2. Retrato | `PersonSegmenter`, `DepthEstimator`, máscara de retrato | Refinar só o sujeito exige a máscara entrar no passe da IA (blocos por máscara). Projeto médio |
| 2. **Pro** | Pro grava DNG + JPEG | **Grande:** alimentar a IA com o DNG exige demosaico, balanço de branco e tom próprios (o app não tem). É o projeto de RAW, não um ajuste. Prometer "fidelidade aos controles manuais" sem ver um DNG real não é seguro |
| 3. Duas etapas | `NcnnDenoiser` (NAFNet) e `DetailRestorer` (Real-ESRGAN com `DetailGate`) já são separados. `TileGuard` com descarte e fallback (0.38.8) | Real-ESRGAN pode **inventar** textura (o `DetailGate` existe por isso). Sobreposição e blend suave: hoje o bloco usa margem de 16 px sem blend; fácil de acrescentar |
| 4. Fila e pinça | Fila assíncrona, estado "em fila/rodando/concluída", `RegionRefine` na Revisão (a partir de 2×, até 992 px, 8× de zoom máximo) | O dono quer **tirar a Revisão** no visual novo: a pinça com IA na região precisa existir na galeria interna, dentro da 0.40. Zoom da Revisão está limitado a 8× |
| 5. Térmico | `DenoisePolicy.allowed`: com estado ≥ moderado a IA **para** (não desacelera) | Desacelerar em vez de parar é mudança de regra. Risco de aquecer mais. Decisão do dono |
| 5. NPU / QNN | ncnn + Vulkan | Não verifiquei suporte de LiteRT/QNN no S24 Ultra para este uso; precisa de pesquisa e de medição |

Ordem que eu sugiro na 0.40.0 (a confirmar com o dono depois dos testes): (a) visual novo (topo, zoom 20×/30×, sem Revisão), (b) pinça com IA na galeria interna, (c) política de IA com medida dupla e diagnóstico, (d) ritmo térmico. O que depende de RAW (Pro) fica fora, salvo aprovação explícita.
