package com.experimentoslcs.financas.basededados

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.time.YearMonth

/**
 * Tela principal com abas na parte de baixo:
 * Lançamentos (formulário), Indicadores, Lista do mês, Metas e caixinhas e Ajustes.
 */
@Composable
fun TelaPrincipal(inicial: String = "form") {
    var vista by rememberSaveable { mutableStateOf(inicial) }
    var editando by remember { mutableStateOf<Lanc?>(null) }
    var mesEscolhido by remember { mutableStateOf(mesPadrao()) }
    // Se o ano voltar a ficar escondido (liberação adiada), as telas passam para o último que aparece.
    val mes = mesEscolhido.withYear(minOf(mesEscolhido.year, anosDoApp().last))
    var categoria by remember { mutableStateOf<Long?>(null) }
    val guardadas = rememberSaveableStateHolder()
    PedirNotificacao()
    // Telas que ficam dentro de outra (edição, cadastro, detalhe de categoria) ganham o voltar no topo.
    val voltar: (() -> Unit)? = when {
        editando != null -> ({ editando = null })
        vista.startsWith("cad:") -> ({ vista = "ajustes" })
        vista == "ind" && categoria != null -> ({ categoria = null })
        else -> null
    }
    BackHandler(enabled = voltar != null || vista != "form") {
        if (voltar != null) voltar() else vista = "form"
    }
    val titulo = when {
        editando != null -> "Editar lançamento"
        vista == "ind" && categoria != null ->
            App.banco?.categorias("gasto", true)?.firstOrNull { it.id == categoria }?.nome ?: "Sem categoria"
        vista == "form" -> "Novo lançamento"
        vista == "lista" -> "Lançamentos do mês"
        vista == "ind" -> "Indicadores"
        vista == "metas" -> "Metas e cofrinhos"
        vista == "ajustes" -> "Ajustes"
        else -> tituloCadastro(vista.removePrefix("cad:"))
    }
    val chave = when {
        editando != null -> "editar:${editando?.id}"
        vista == "ind" && categoria != null -> "detalhe:$categoria"
        else -> vista
    }
    val aba = if (editando != null) "lista" else if (vista.startsWith("cad:")) "ajustes" else vista
    // As telas entram do lado em que estão na barra de baixo; as que ficam dentro de outra vêm da direita.
    val lugar = ABAS.indexOfFirst { it.first == aba } * 2 + if (voltar != null) 1 else 0
    Column(Modifier.fillMaxSize().fechaTecladoAoTocarFora()) {
        Cabecalho(titulo, lugar = lugar, voltar = voltar)
        Box(Modifier.weight(1f).deslizando(lugar, aoAbrir = true)) {
            TelaGuardada(guardadas, chave, ehAba = voltar == null) {
                val e = editando
                when {
                    e != null -> TelaLancar(e) { editando = null }
                    vista == "form" -> TelaLancar(null) {}
                    vista == "lista" -> TelaLista(mes, { mesEscolhido = it }) { editando = it }
                    vista == "ind" -> TelaIndicadores(mes, { mesEscolhido = it }, categoria) { categoria = it }
                    vista == "metas" -> TelaMetas(mes) { mesEscolhido = it }
                    vista == "ajustes" -> TelaAjustes { vista = "cad:$it" }
                    else -> TelaCadastro(vista.removePrefix("cad:"))
                }
            }
        }
        Abas(aba) {
            editando = null
            categoria = null
            vista = it
        }
    }
}

/**
 * Cada aba guarda a posição da rolagem, a parte escolhida e o que estava aberto, e volta assim.
 * As telas que ficam dentro de outra (edição, cadastro, detalhe de categoria) começam sempre no topo.
 */
@Composable
private fun TelaGuardada(guardadas: SaveableStateHolder, chave: String, ehAba: Boolean, conteudo: @Composable () -> Unit) = key(chave) {
    if (ehAba) guardadas.SaveableStateProvider(chave, conteudo) else conteudo()
}

private val ABAS = listOf(
    Triple("form", "✏️", "Lançamentos"), Triple("ind", "📊", "Indicadores"),
    Triple("lista", "📋", "Lista"), Triple("metas", "🎯", "Metas"), Triple("ajustes", "⚙️", "Ajustes")
)

/** Barra de abas fixa embaixo; a aba ativa fica na cor de destaque. */
@Composable
private fun Abas(ativa: String, aoEscolher: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Cartao)) {
        HorizontalDivider(color = Linha, thickness = 1.dp)
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
            ABAS.forEach { (chave, icone, rotulo) ->
                val sel = chave == ativa
                val forca by animateFloatAsState(if (sel) 1f else 0f, Ritmo.lugar(), label = "aba")
                val tinta by animateColorAsState(if (sel) DestaqueTexto else Suave, Ritmo.cor(), label = "texto da aba")
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Destaque.copy(alpha = 0.14f * forca))
                        .clickable { aoEscolher(chave) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        icone, fontSize = 20.sp,
                        modifier = Modifier.graphicsLayer {
                            scaleX = 1f + 0.12f * forca
                            scaleY = scaleX
                        }
                    )
                    Text(
                        rotulo, fontSize = 11.sp, letterSpacing = 0.sp, maxLines = 1, softWrap = false, color = tinta,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PedirNotificacao() {
    val ctx = LocalContext.current
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        val p = App.prefs(ctx)
        if (!p.getBoolean("pediuNotificacao", false) &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            p.edit().putBoolean("pediuNotificacao", true).apply()
            pedir.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** Aviso amarelo no topo do formulário quando o backup está atrasado. */
@Composable
fun AvisoBackup() {
    val ctx = LocalContext.current
    val v = App.versao
    val dias = remember(v) { Backup.diasSem(ctx) }
    val nunca = remember(v) { Backup.ultimo(ctx) == 0L }
    val temDados = remember(v) { (App.banco?.contarLancamentos() ?: 0) > 0 }
    if (dias < 7 || !temDados) return
    AvisoAmarelo(if (nunca) "Você ainda não fez backup." else "Último backup há $dias dias.", "Fazer agora") {
        try {
            val f = Backup.fazer(ctx)
            App.mudou()
            aviso(ctx, "Backup salvo em Backups: ${f.name}")
        } catch (e: Exception) {
            aviso(ctx, "Backup falhou: ${e.message}")
        }
    }
}

// ---------------- Lançamentos do mês ----------------

@Composable
fun TelaLista(mes: YearMonth, aoMudarMes: (YearMonth) -> Unit, aoEditar: (Lanc) -> Unit) {
    val banco = App.banco ?: return
    val v = App.versao
    var tipo by rememberSaveable { mutableStateOf("gasto") }
    var escolherMes by remember { mutableStateOf(false) }
    val todos = remember(mes, v) { banco.lancamentos(mes) }
    val lista = todos.filter { it.tipo == tipo }
    PaginaComAno(mes, aoMudarMes) {
        Seletor(listOf("gasto" to "Gastos", "ganho" to "Ganhos", "investimento" to "Investimentos"), tipo, ::corTipo) { tipo = it }
        Spacer(Modifier.height(14.dp))
        AvisoDoAno(banco, mes.year)
        NavegaMes(mes, aoMudarMes) { escolherMes = true }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.deslizando(mes).deslizando(TIPOS.indexOf(tipo))) { LancamentosDaLista(lista, tipo, aoEditar) }
    }
    Enquanto(escolherMes) { FolhaMes(mes, anosDoApp(), { escolherMes = false }, aoMudarMes) }
}

@Composable
private fun LancamentosDaLista(lista: List<Lanc>, tipo: String, aoEditar: (Lanc) -> Unit) {
    if (lista.isEmpty()) {
        Text(
            "Nada lançado neste mês.", color = Suave, textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 30.dp)
        )
    } else {
        val n = lista.size
        Text(
            "$n ${if (n == 1) "lançamento" else "lançamentos"} · ${if (tipo == "investimento") "guardado" else "total"} " +
                "${Dinheiro.txt(lista.sumOf { if (it.movimento == "resgate") -it.valor else it.valor })} · toque para editar",
            fontSize = 14.sp, color = Suave, modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 10.dp)
        )
        CartaoFaixa(corTipo(tipo), PaddingValues(0.dp)) {
            lista.forEachIndexed { i, l ->
                if (i > 0) HorizontalDivider(color = Linha, thickness = 1.dp)
                LinhaLanc(l) { aoEditar(l) }
            }
        }
    }
}

@Composable
private fun LinhaLanc(l: Lanc, aoTocar: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = aoTocar)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(l.descricao, fontWeight = FontWeight.Medium, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                detalhes(l),
                fontSize = 13.sp, color = Suave, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Text((if (l.movimento == "resgate") "−" else "") + Dinheiro.txt(l.valor), fontWeight = FontWeight.Medium, fontSize = 16.sp)
    }
}

/** A linha de baixo de um lançamento: dia, mês em que conta, categoria e forma, parcela e tipos de gasto. */
fun detalhes(l: Lanc): String = l.data.format(FmtDiaMes) + mesDiferente(l) + listOfNotNull(
    l.detalhe.ifEmpty { null }, if (l.parcela != null && l.de != null) "${l.parcela}/${l.de}" else null,
    "Assinatura".takeIf { l.assinatura }, "Fixo".takeIf { l.fixo }, "Supérfluo".takeIf { l.superfluo }
).joinToString("") { " · $it" }

/** " · conta em fevereiro", quando o mês do lançamento não é o da data. */
fun mesDiferente(l: Lanc): String = if (l.mes == YearMonth.from(l.data)) "" else " · conta em ${mesDaConta(l)}"
