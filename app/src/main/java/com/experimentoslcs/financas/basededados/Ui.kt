@file:OptIn(ExperimentalTextApi::class, ExperimentalMaterial3Api::class)

package com.experimentoslcs.financas.basededados

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.YearMonth

// ---------- Cores ----------
// Temas claro, escuro e AMOLED.
// As cores que mudam com o tema são lidas na hora (App.escuro), e a tela se redesenha ao trocar.
private fun t(claro: Long, escuro: Long, amoled: Long = escuro) = Color(if (App.amoled) amoled else if (App.escuro) escuro else claro)


val Destaque: Color get() = App.destaque.base
val DestaqueEscuro: Color get() = App.destaque.escuro
val DestaqueTexto: Color get() = if (App.escuro) App.destaque.textoNoEscuro else App.destaque.textoNoClaro
/** Texto por cima da cor de destaque. */
val SobreDestaque: Color get() = App.destaque.sobre
/** Texto por cima de uma cor cheia: na de destaque, o dela; nas outras, branco. */
private fun sobre(fundo: Color) = if (fundo == Destaque) SobreDestaque else Color.White
/** Verde de "coisa boa" (saldo positivo, gasto que caiu): não muda com o destaque. */
val VerdeBom: Color get() = t(0xFF156B54, 0xFF4CC39A)
// AMOLED: o tema escuro com fundo preto puro e cartões quase pretos.
// Modo escuro: fundos, linhas e textos em cinza NEUTRO, sem puxar para o verde nem para a cor de destaque.
val Fundo: Color get() = t(0xFFEEF2EF, 0xFF121212, 0xFF000000)
val Cartao: Color get() = t(0xFFFFFFFF, 0xFF1E1E1E, 0xFF101010)
val Neutro: Color get() = t(0xFFE3E7E4, 0xFF2E2E2E, 0xFF242424)
val Leve: Color get() = t(0xFFF4F7F5, 0xFF262626, 0xFF1B1B1B)
val Tinta: Color get() = t(0xFFE6ECEA, 0xFF282828, 0xFF1B1B1B)
val Linha: Color get() = t(0xFFDDE3DF, 0xFF333333, 0xFF2A2A2A)
val Texto: Color get() = t(0xFF1F2A25, 0xFFE8E8E8)
val Suave: Color get() = t(0xFF5C6B62, 0xFF9E9E9E)
val Vermelho: Color get() = t(0xFFD93B30, 0xFFF0605A)
val CorGasto = Color(0xFFE5484D)
val CorGanho = Color(0xFF12B76A)
val CorInvestimento: Color get() = t(0xFF7B1E57, 0xFFB5538C)
/** Perto do teto. */
val CorAtencao = Color(0xFFE09B00)
val CorAtencaoTexto: Color get() = t(0xFF996900, 0xFFF0B429)
val AmareloFundo: Color get() = t(0xFFFFF4CC, 0xFF3A3115)
val AmareloTexto: Color get() = t(0xFF6B4E00, 0xFFF3D57A)
private val Dica: Color get() = t(0xFFA9B3AD, 0xFF636363)

fun corTipo(tipo: String): Color = when (tipo) {
    "gasto" -> CorGasto
    "ganho" -> CorGanho
    else -> CorInvestimento
}

fun aviso(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

// ---------- Fontes embutidas ----------
private fun fonte(id: Int, peso: Int) = Font(
    id, weight = FontWeight(peso), variationSettings = FontVariation.Settings(FontVariation.weight(peso))
)

val Montserrat = FontFamily(fonte(R.font.montserrat, 600), fonte(R.font.montserrat, 700))
val Roboto = FontFamily(fonte(R.font.roboto, 400), fonte(R.font.roboto, 500), fonte(R.font.roboto, 700))

private val tipografia = Typography().let { b ->
    Typography(
        displayLarge = b.displayLarge.copy(fontFamily = Roboto), displayMedium = b.displayMedium.copy(fontFamily = Roboto),
        displaySmall = b.displaySmall.copy(fontFamily = Roboto), headlineLarge = b.headlineLarge.copy(fontFamily = Roboto),
        headlineMedium = b.headlineMedium.copy(fontFamily = Roboto), headlineSmall = b.headlineSmall.copy(fontFamily = Roboto),
        titleLarge = b.titleLarge.copy(fontFamily = Roboto), titleMedium = b.titleMedium.copy(fontFamily = Roboto),
        titleSmall = b.titleSmall.copy(fontFamily = Roboto), bodyLarge = b.bodyLarge.copy(fontFamily = Roboto),
        bodyMedium = b.bodyMedium.copy(fontFamily = Roboto), bodySmall = b.bodySmall.copy(fontFamily = Roboto),
        labelLarge = b.labelLarge.copy(fontFamily = Roboto), labelMedium = b.labelMedium.copy(fontFamily = Roboto),
        labelSmall = b.labelSmall.copy(fontFamily = Roboto)
    )
}

@Composable
fun Tema(conteudo: @Composable () -> Unit) {
    // Claro ou escuro conforme a escolha nos Ajustes (não segue o modo do celular).
    val esquema = if (App.escuro) darkColorScheme(
        primary = Destaque, onPrimary = SobreDestaque, secondary = DestaqueEscuro,
        background = Fundo, onBackground = Texto, surface = Cartao, onSurface = Texto,
        surfaceVariant = Leve, onSurfaceVariant = Suave, outline = Linha,
        surfaceContainerLow = Cartao, surfaceContainer = Cartao, surfaceContainerHigh = Cartao
    ) else lightColorScheme(
        primary = Destaque, onPrimary = SobreDestaque, secondary = DestaqueEscuro,
        background = Fundo, onBackground = Texto, surface = Cartao, onSurface = Texto,
        surfaceVariant = Leve, onSurfaceVariant = Suave, outline = Linha,
        surfaceContainerLow = Cartao, surfaceContainer = Cartao, surfaceContainerHigh = Cartao
    )
    MaterialTheme(colorScheme = esquema, typography = tipografia) {
        Surface(color = Fundo, contentColor = Texto) { TrocaSuave(conteudo) }
    }
}

// ---------- Componentes ----------

/** Barra do topo na cor de destaque, com voltar à esquerda (opcional), título e botão à direita. [lugar]: a posição da tela no app, para o título entrar do mesmo lado que ela. */
@Composable
fun Cabecalho(titulo: String, sub: String? = null, botao: String? = null, lugar: Int = 0, voltar: (() -> Unit)? = null, aoBotao: () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Destaque)
            .deslizando(lugar)
            .padding(start = if (voltar != null) 8.dp else 18.dp, end = 18.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Botão de voltar no canto superior esquerdo, nas telas que ficam dentro de outra.
        if (voltar != null) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = voltar),
                contentAlignment = Alignment.Center
            ) { Text("←", color = SobreDestaque, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(6.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                titulo, color = SobreDestaque, fontFamily = Montserrat, fontWeight = FontWeight.Bold,
                fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (sub != null) Text(sub, color = SobreDestaque.copy(alpha = 0.9f), fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
        if (botao != null) {
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(SobreDestaque.copy(alpha = 0.16f))
                    .clickable(onClick = aoBotao)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) { Text(botao, color = SobreDestaque, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
        }
    }
}

/** Seletor em pílula (💸 Gasto | 💰 Ganho | 🐷 Investimento), com a cor do item ativo. */
@Composable
fun Seletor(opcoes: List<Pair<String, String>>, sel: String, corAtiva: (String) -> Color, aoEscolher: (String) -> Unit) {
    // A pílula cheia corre até a opção tocada.
    val lugar by animateFloatAsState(opcoes.indexOfFirst { it.first == sel }.coerceAtLeast(0).toFloat(), Ritmo.lugar(), label = "seletor")
    val cheia by animateColorAsState(corAtiva(sel), Ritmo.cor(), label = "cor do seletor")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Tinta)
            .padding(4.dp)
            .drawBehind {
                val largura = size.width / opcoes.size
                drawRoundRect(cheia, Offset(largura * lugar, 0f), Size(largura, size.height), CornerRadius(9.dp.toPx()))
            }
    ) {
        opcoes.forEach { (chave, rotulo) ->
            val ativo = chave == sel
            val tinta by animateColorAsState(if (ativo) sobre(corAtiva(chave)) else Suave, Ritmo.cor(), label = "texto do seletor")
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { aoEscolher(chave) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(rotulo, color = tinta, fontSize = if (opcoes.size > 2) 13.sp else 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

/** Opção em pílula: contorno cinza; escolhida fica cheia com a cor dela. */
@Composable
fun Chip(texto: String, c: Color, sel: Boolean, aoTocar: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    val fundo by animateColorAsState(if (sel) c else Cartao, Ritmo.cor(), label = "opção")
    val contorno by animateColorAsState(if (sel) c else Linha, Ritmo.cor(), label = "contorno")
    val tinta by animateColorAsState(if (sel) Color.White else Suave, Ritmo.cor(), label = "texto da opção")
    Box(
        Modifier
            .clip(forma)
            .background(fundo)
            .border(1.5.dp, contorno, forma)
            .clickable(onClick = aoTocar)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(texto, color = tinta, fontSize = 14.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
    }
}

/** Etiqueta colorida só para mostrar (fundo claro da cor, texto na cor). */
@Composable
fun Selo(texto: String, c: Color) {
    Text(
        texto, color = c, fontWeight = FontWeight.Bold, fontSize = 14.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.copy(alpha = 0.13f))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

/** Cartão branco arredondado, com faixa colorida à esquerda (cor do tipo). */
@Composable
fun CartaoFaixa(faixa: Color?, interno: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp), conteudo: @Composable ColumnScope.() -> Unit) {
    val corFaixa by animateColorAsState(faixa ?: Color.Transparent, Ritmo.cor(), label = "faixa")
    // Faixa desenhada no fundo (sem medida intrínseca, que cortava caixas de marcar).
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Cartao)
            .then(if (faixa != null) Modifier.drawBehind { drawRect(corFaixa, size = Size(5.dp.toPx(), size.height)) } else Modifier)
            .padding(start = if (faixa != null) 5.dp else 0.dp)
            .padding(interno),
        content = conteudo
    )
}

/** Um campo do formulário: rótulo pequeno em cima, valor embaixo e linha divisória. */
@Composable
fun Campo(rotulo: String, modifier: Modifier = Modifier, ultimo: Boolean = false, conteudo: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 8.dp)
    ) {
        Text(rotulo, fontSize = 12.sp, color = Suave)
        Spacer(Modifier.height(4.dp))
        conteudo()
    }
    if (!ultimo) HorizontalDivider(color = Linha, thickness = 1.dp)
}

@Composable
fun Entrada(valor: String, aoMudar: (String) -> Unit, dica: String = "", teclado: KeyboardOptions = KeyboardOptions.Default) {
    BasicTextField(
        value = valor, onValueChange = aoMudar, singleLine = true,
        textStyle = TextStyle(fontFamily = Roboto, fontSize = 17.sp, color = Texto),
        keyboardOptions = teclado, cursorBrush = SolidColor(Destaque),
        modifier = Modifier.fillMaxWidth().campoDeTexto(),
        decorationBox = { campo ->
            Box {
                if (valor.isEmpty()) Text(dica, fontSize = 17.sp, color = Dica)
                campo()
            }
        }
    )
}

/** O último toque começou num campo de texto? */
private var tocouNumCampo = false

/** Marca os campos em que tocar não fecha o teclado. */
fun Modifier.campoDeTexto() = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        tocouNumCampo = true
    }
}

/**
 * Tocar fora dos campos tira a seleção do campo e fecha o teclado. Vale também para botões e opções,
 * que continuam funcionando no mesmo toque. Arrastar para rolar não fecha.
 */
@Composable
fun Modifier.fechaTecladoAoTocarFora(): Modifier {
    val foco = LocalFocusManager.current
    return pointerInput(foco) {
        awaitEachGesture {
            // No passe inicial a tela vem antes dos campos, que marcam o toque deles em seguida.
            val inicio = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            tocouNumCampo = false
            var arrastou = false
            do {
                val evento = awaitPointerEvent(PointerEventPass.Final)
                if (evento.changes.any { (it.position - inicio.position).getDistance() > viewConfiguration.touchSlop }) arrastou = true
            } while (evento.changes.any { it.pressed })
            // Só ao soltar: se o teclado descesse antes, o botão sairia de baixo do dedo.
            if (!arrastou && !tocouNumCampo) foco.clearFocus()
        }
    }
}

/** Valor que abre uma lista para escolher (texto + ▾). */
@Composable
fun Escolha(texto: String, vazio: Boolean = false, aoTocar: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = aoTocar)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(texto, Modifier.weight(1f), fontSize = 17.sp, color = if (vazio) Dica else Texto, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("▾", color = Suave, fontSize = 14.sp)
    }
}

/** Caixa branca de filtro (ex.: mês da lista). */
@Composable
fun CaixaEscolha(texto: String, noTexto: Modifier = Modifier, aoTocar: () -> Unit) {
    val forma = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(Cartao)
            .border(1.5.dp, Tinta, forma)
            .clickable(onClick = aoTocar)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(texto, Modifier.weight(1f).then(noTexto), fontSize = 16.sp)
        Text("▾", color = Suave, fontSize = 14.sp)
    }
}

/** Mês com setas para o anterior e o seguinte, que passam de um ano para o outro; tocar no nome abre os 12 meses. */
@Composable
fun NavegaMes(mes: YearMonth, aoMudar: (YearMonth) -> Unit, aoAbrir: () -> Unit) {
    val anos = anosDoApp()
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        SetaMes("‹", "Mês anterior", mes > YearMonth.of(anos.first, 1)) { aoMudar(mes.minusMonths(1)) }
        Box(Modifier.weight(1f)) { CaixaEscolha(nomeMes(mes), Modifier.deslizando(mes), aoAbrir) }
        SetaMes("›", "Próximo mês", mes < YearMonth.of(anos.last, 12)) { aoMudar(mes.plusMonths(1)) }
    }
}

@Composable
private fun SetaMes(seta: String, descricao: String, ativa: Boolean, aoTocar: () -> Unit) {
    val forma = RoundedCornerShape(10.dp)
    Box(
        Modifier.width(48.dp).fillMaxHeight().alpha(if (ativa) 1f else 0.4f).clip(forma).background(Cartao).border(1.5.dp, Tinta, forma)
            .clickable(enabled = ativa, onClick = aoTocar).semantics { contentDescription = descricao },
        contentAlignment = Alignment.Center
    ) { Text(seta, fontSize = 22.sp, color = DestaqueTexto) }
}

enum class Estilo { Principal, Claro, Perigo }

@Composable
fun Botao(
    texto: String,
    modifier: Modifier = Modifier,
    estilo: Estilo = Estilo.Principal,
    cor: Color = Destaque,
    ativo: Boolean = true,
    aEsquerda: Boolean = false,
    aoTocar: () -> Unit
) {
    val forma = RoundedCornerShape(12.dp)
    // Afunda um pouco enquanto está apertado; apagado e aceso aos poucos.
    val toque = remember { MutableInteractionSource() }
    val apertado by toque.collectIsPressedAsState()
    val escala by animateFloatAsState(if (apertado) 0.97f else 1f, Ritmo.cor(), label = "botão")
    val forca by animateFloatAsState(if (ativo) 1f else 0.5f, Ritmo.cor(), label = "botão ativo")
    val fundo = when (estilo) {
        Estilo.Principal -> cor
        Estilo.Claro -> Neutro
        Estilo.Perigo -> Cartao
    }
    val tinta = when (estilo) {
        Estilo.Principal -> sobre(cor)
        Estilo.Claro -> Texto
        Estilo.Perigo -> Vermelho
    }
    Box(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = escala
                scaleY = escala
                alpha = forca
            }
            .clip(forma)
            .background(fundo)
            .then(if (estilo == Estilo.Perigo) Modifier.border(1.5.dp, Vermelho, forma) else Modifier)
            .clickable(toque, LocalIndication.current, enabled = ativo, onClick = aoTocar)
            .padding(horizontal = if (aEsquerda) 18.dp else 15.dp, vertical = 15.dp),
        contentAlignment = if (aEsquerda) Alignment.CenterStart else Alignment.Center
    ) {
        Text(texto, color = tinta, fontFamily = Montserrat, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, textAlign = TextAlign.Center)
    }
}

/** Folha que sobe de baixo (menu, listas de escolha, confirmações). */
@Composable
fun Folha(aoFechar: () -> Unit, titulo: String? = null, sub: String? = null, conteudo: @Composable ColumnScope.() -> Unit) {
    val folha = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = aoFechar,
        sheetState = folha,
        containerColor = Cartao,
        contentColor = Texto,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = null
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .descendoAoSair(folha)
                .fechaTecladoAoTocarFora()
                .verticalScroll(rememberScrollState())
                .padding(top = 20.dp, bottom = 22.dp)
        ) {
            if (titulo != null) Text(
                titulo, fontFamily = Montserrat, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = DestaqueTexto,
                modifier = Modifier.padding(horizontal = 18.dp)
            )
            if (sub != null) Text(sub, color = Suave, fontSize = 14.sp, modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp))
            Spacer(Modifier.height(12.dp))
            conteudo()
        }
    }
}

/** Título de grupo dentro de uma lista de escolha. */
@Composable
fun GrupoOpcoes(texto: String, c: Color = Suave) {
    Text(
        texto.uppercase(), fontFamily = Montserrat, fontWeight = FontWeight.Bold, fontSize = 12.sp,
        letterSpacing = 0.5.sp, color = c, modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp)
    )
}

/** Uma linha de uma lista de escolha; a escolhida fica verde com ✓. */
@Composable
fun Opcao(texto: String, sel: Boolean, aoTocar: () -> Unit) {
    HorizontalDivider(color = Leve, thickness = 1.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (sel) Leve else Cartao)
            .clickable(onClick = aoTocar)
            .padding(horizontal = 18.dp, vertical = 13.dp)
    ) {
        Text(
            texto, Modifier.weight(1f), fontSize = 17.sp,
            color = if (sel) DestaqueTexto else Texto, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
        )
        if (sel) Text("✓", color = DestaqueTexto, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

/** Folha para escolher o mês. */
@Composable
fun FolhaMes(atual: YearMonth, anos: IntRange, aoFechar: () -> Unit, aoEscolher: (YearMonth) -> Unit) {
    var ano by remember { mutableStateOf(atual.year.coerceIn(anos)) }
    Folha(aoFechar, "Mês") {
        // Com um ano só, não há o que escolher.
        if (anos.first < anos.last) Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 8.dp)) { EscolhaAno(ano, anos) { ano = it } }
        for (m in 1..12) {
            val ym = YearMonth.of(ano, m)
            Opcao(nomeMes(ym), ym == atual) { aoEscolher(ym); aoFechar() }
        }
    }
}

/** Seção branca dos indicadores, com título verde. */
@Composable
fun Secao(titulo: String, sub: String? = null, conteudo: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Cartao)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(titulo, fontFamily = Montserrat, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = DestaqueTexto)
        if (sub != null) Text(sub, fontSize = 12.sp, color = Suave, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(10.dp))
        Lugar(titulo) { conteudo() }
    }
}

/** Quadradinho de indicador: rótulo pequeno e valor grande. */
@Composable
fun Kpi(rotulo: String, valor: String, modifier: Modifier = Modifier, c: Color = Texto) {
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Leve)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(rotulo, fontSize = 12.sp, color = Suave)
        Text(valor, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c, modifier = Modifier.padding(top = 1.dp))
    }
}

@Composable
fun Ponto(c: Color, tam: Int = 9) {
    Box(
        Modifier
            .size(tam.dp)
            .background(c, CircleShape)
    )
}

/** Rosca com o total no meio e legenda embaixo (nome, valor e %). */
@Composable
fun Rosca(fatias: List<Fatia>, vazio: String, aoTocar: ((Fatia) -> Unit)? = null) {
    val total = fatias.sumOf { maxOf(0L, it.valor) }
    if (total <= 0L) {
        Text(
            vazio, fontSize = 13.sp, color = Suave, textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Leve)
                .padding(vertical = 14.dp)
        )
        return
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(contentAlignment = Alignment.Center) {
            val anel = crescer()
            Canvas(Modifier.size(144.dp).then(anel.modifier)) {
                val grossura = 20.dp.toPx()
                val lado = size.minDimension - grossura
                val canto = (size.minDimension - lado) / 2
                var inicio = -90f
                fatias.filter { it.valor > 0 }.forEach { f ->
                    val arco = 360f * f.valor / total * anel.parte
                    drawArc(
                        color = cor(f.cor), startAngle = inicio, sweepAngle = arco, useCenter = false,
                        topLeft = Offset(canto, canto), size = Size(lado, lado), style = Stroke(grossura)
                    )
                    inicio += arco
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val valor = Dinheiro.txt(total)
                Text("Total", fontSize = 12.sp, color = Suave)
                Text(valor, fontSize = if (valor.length > 12) 12.sp else 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Column(Modifier.fillMaxWidth()) {
            fatias.filter { it.valor > 0 }.forEach { f ->
                Row(
                    Modifier
                        .then(if (aoTocar != null) Modifier.clickable { aoTocar(f) } else Modifier)
                        .padding(vertical = if (aoTocar != null) 6.dp else 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Ponto(cor(f.cor))
                    Spacer(Modifier.width(6.dp))
                    Text(f.nome, Modifier.weight(1f), fontSize = 13.sp)
                    Text(Dinheiro.txt(f.valor), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(
                        pct(f.valor.toDouble() / total), fontSize = 12.sp, color = Suave, textAlign = TextAlign.End,
                        modifier = Modifier.width(44.dp)
                    )
                    if (aoTocar != null) Text("›", fontSize = 18.sp, color = Suave, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

/** Barra de uma meta: quanto do teto já foi (ou quanto do mínimo já chegou). [qual] separa as barras de uma mesma seção. */
@Composable
fun BarraMeta(fracao: Double, c: Color, qual: Any = "") = Box(
    Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(Neutro).enchendo(fracao, c, qual)
)

/** Parte que abre e fecha ao tocar, com a setinha das categorias. */
@Composable
fun Dobra(titulo: String, conteudo: @Composable ColumnScope.() -> Unit) {
    var aberta by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).clickable { aberta = !aberta }.padding(horizontal = 4.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(titulo, Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = DestaqueTexto)
        Setinha(aberta, if (aberta) DestaqueTexto else Suave)
    }
    AnimatedVisibility(aberta, enter = expandVertically(Ritmo.lugar()) + fadeIn(Ritmo.lugar()), exit = shrinkVertically(Ritmo.lugar()) + fadeOut(Ritmo.cor())) {
        Column(content = conteudo)
    }
}

/** A setinha do que abre e fecha: gira ao mudar. */
@Composable
fun Setinha(aberta: Boolean, c: Color) {
    val giro by animateFloatAsState(if (aberta) 180f else 0f, Ritmo.lugar(), label = "setinha")
    Text("▾", fontSize = 16.sp, color = c, modifier = Modifier.graphicsLayer { rotationZ = giro })
}

@Composable
fun Vazio(texto: String) = Text(
    texto, fontSize = 13.sp, color = Suave, textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Leve).padding(vertical = 14.dp, horizontal = 10.dp)
)

/** Faixa de aviso amarela (ex.: backup atrasado), com ação opcional. */
@Composable
fun AvisoAmarelo(texto: String, acao: String? = null, aoAcao: () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(AmareloFundo)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(texto, Modifier.weight(1f), fontSize = 14.sp, color = AmareloTexto)
        if (acao != null) Text(
            acao, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AmareloTexto,
            modifier = Modifier
                .clickable(onClick = aoAcao)
                .padding(start = 10.dp)
        )
    }
}

/** Título de grupo nas telas de ajustes (verde, Montserrat). */
@Composable
fun TituloGrupo(texto: String) {
    Text(
        texto, fontFamily = Montserrat, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = DestaqueTexto,
        modifier = Modifier.padding(start = 2.dp, top = 12.dp, bottom = 8.dp)
    )
}

/** Cartão de configuração (branco, cantos 14). */
@Composable
fun CartaoCfg(conteudo: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Cartao)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = conteudo
    )
}
