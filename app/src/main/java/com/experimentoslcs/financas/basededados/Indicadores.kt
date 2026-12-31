package com.experimentoslcs.financas.basededados

import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

val CorFixo: Color get() = if (App.escuro) Color(0xFF6C7AE0) else Color(0xFF1A2A80)
private val CorVariavel = Color(0xFF9CC5B5)
private val CorAssinatura = Color(0xFF00838F)
val CorSuperfluo = Color(0xFFF5B400)
private const val SEM_COR = "#78909C"
val INICIAIS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
private val CURTOS = listOf("Jan", "Fev", "Mar", "Abr", "Mai", "Jun", "Jul", "Ago", "Set", "Out", "Nov", "Dez")

/**
 * Indicadores do mês e do ano; os de metas e cofrinhos estão em IndicadoresMetas.kt.
 * Mês: resumo, metas, Fique de olho, categorias (tocar abre o detalhe), formas, assinaturas, fixos, supérfluos,
 * faturas e parceladas, ganhos, ganhos x gastos, investimentos.
 * Ano: resumo e projeção, evolução, custo fixo, categorias em cada mês, placar das metas, caixinhas.
 */
@Composable
fun TelaIndicadores(mes: YearMonth, aoMudarMes: (YearMonth) -> Unit, detalhe: Long?, aoDetalhe: (Long?) -> Unit) {
    val banco = App.banco ?: return
    val v = App.versao
    var aba by rememberSaveable { mutableStateOf("mes") }
    var escolherMes by remember { mutableStateOf(false) }
    val cats = remember(v) { banco.categorias("gasto", true).associateBy { it.id } }
    val formas = remember(v) { banco.itens("formas", true).associateBy { it.id } }
    PaginaComAno(mes, aoMudarMes, mostrarAno = detalhe == null) {
        val d = detalhe
        if (d != null) {
            Lugar("categoria/$d/$mes") { DetalheCategoria(banco, mes, d, cats, formas) }
        } else {
            Seletor(listOf("mes" to "Mês", "ano" to "Ano ${mes.year}"), aba, { Destaque }) { aba = it }
            Spacer(Modifier.height(12.dp))
            AvisoDoAno(banco, mes.year)
            Column(Modifier.deslizando(if (aba == "mes") 0 else 1)) {
                if (aba == "mes") {
                    NavegaMes(mes, aoMudarMes) { escolherMes = true }
                    Spacer(Modifier.height(12.dp))
                    Column(Modifier.deslizando(mes)) { Lugar("indicadores/$mes") { AbaMes(banco, mes, cats, formas) { aoDetalhe(it) } } }
                } else {
                    Column(Modifier.deslizando(mes.year)) { Lugar("indicadores/${mes.year}") { AbaAno(banco, cats, mes.year) } }
                }
            }
        }
    }
    Enquanto(escolherMes) { FolhaMes(mes, anosDoApp(), { escolherMes = false }, aoMudarMes) }
}

/**
 * O começo do resumo: o saldo num número só, com o que veio de antes e os saques em avisos dentro
 * dele; o alerta da [ajuda], se houver; recebido e gasto; e o guardado, se houver. Em janeiro e no ano, tocar no aviso
 * muda o saldo de 01/01. O saldo em 01/01 pode ser ocultado nos Ajustes ([ItemIndicador.SALDO_INICIAL]), sem mudar o saldo.
 */
@Composable
private fun Resumo(banco: Banco, rotulo: String, mes: YearMonth, anterior: Long, saldo: Long, t: Totais, informado: Boolean, ajuda: Ajuda? = null) {
    val mostrarAntes = mes.monthValue != 1 || !informado || App.mostra(ItemIndicador.SALDO_INICIAL)
    var editar by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Leve).padding(vertical = 8.dp)) {
        Text(rotulo, fontSize = 12.sp, color = Suave, modifier = Modifier.padding(horizontal = 10.dp))
        Text(
            Dinheiro.txt(contando(saldo)), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (saldo < 0) Vermelho else VerdeBom,
            modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 1.dp)
        )
        val antes = if (mostrarAntes) avisoDeAntes(mes, anterior, informado) else null
        val saque = avisoDoSaque(t)
        if (antes != null || saque != null) HorizontalDivider(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = Linha, thickness = 1.dp)
        if (antes != null) {
            if (mes.monthValue == 1) Row(
                Modifier.fillMaxWidth().clickable { editar = true }.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Text(antes, Modifier.weight(1f), fontSize = 13.sp, color = Suave)
                Text("Mudar", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = DestaqueTexto)
            } else Text(antes, fontSize = 13.sp, color = Suave, modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp))
        }
        if (saque != null) Text(saque, fontSize = 13.sp, color = Suave, modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp))
    }
    if (ajuda != null) {
        val (titulo, texto) = textoDaAjuda(mes, ajuda, informado)
        Column(
            Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(10.dp)).background(AmareloFundo).padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text("🔔 $titulo", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AmareloTexto)
            Text(texto, fontSize = 13.sp, color = AmareloTexto, modifier = Modifier.padding(top = 2.dp))
        }
    }
    Row(Modifier.padding(vertical = 8.dp)) {
        Kpi("Recebido", Dinheiro.txt(t.recebido), Modifier.weight(1f), CorGanho)
        Spacer(Modifier.width(8.dp))
        Kpi("Gasto", Dinheiro.txt(t.gasto), Modifier.weight(1f), CorGasto)
    }
    if (t.depositado > 0) Kpi("Guardado", Dinheiro.txt(t.depositado), Modifier.fillMaxWidth(), CorInvestimento)
    Enquanto(editar) { FolhaSaldoDaConta(banco, mes.year) { editar = false } }
}

// ---------------- Aba Mês ----------------

@Composable
private fun AbaMes(banco: Banco, mes: YearMonth, cats: Map<Long, Categoria>, formas: Map<Long, Item>, aoAbrir: (Long) -> Unit) {
    val v = App.versao
    val lancs = remember(mes, v) { banco.lancamentos(mes) }
    val t = remember(lancs) { Totais(lancs) }
    val gastos = t.gastos
    val gasto = t.gasto
    val metas = remember(mes, v) { metasDoMes(banco, mes) }
    val caixinhas = remember(v) { resumoCaixinhas(banco) }
    val todas = remember(v) { cats + banco.categorias("ganho", true).associateBy { it.id } }

    val saldos = remember(mes.year, v) { saldosDoAno(banco, mes.year) }
    Secao("Resumo do mês") {
        Resumo(
            banco, "Saldo do mês", mes, saldos.anterior(mes), saldos.saldo(mes), t, saldos.informado, saldos.ajuda(mes)
        )
    }

    MetasNosIndicadores(metas)
    FiqueDeOlho(banco, mes, saldos, cats)

    Secao("Gastos por categoria", if (gastos.isEmpty()) null else "Toque numa categoria para ver o detalhe.") {
        Rosca(porCategoria(gastos, cats), "Nenhum gasto neste mês ainda.") { f -> aoAbrir(f.id) }
        val media = App.mostra(ItemIndicador.MEDIA_POR_DIA)
        val maior = App.mostra(ItemIndicador.MAIOR_GASTO)
        if (gastos.isNotEmpty() && (media || maior)) {
            // No mês corrente a média é pelos dias que já passaram.
            val hoje = hoje()
            val dias = if (YearMonth.from(hoje) == mes) hoje.dayOfMonth else mes.lengthOfMonth()
            Spacer(Modifier.height(10.dp))
            GradeKpis(
                listOfNotNull(
                    if (media) Triple("Média por dia", Dinheiro.txt(gasto / dias), Texto) else null,
                    if (maior) Triple("Maior gasto", Dinheiro.txt(gastos.maxOf { it.valor }), Texto) else null
                )
            )
        }
    }

    Secao("Gastos por forma de pagamento") {
        Rosca(porForma(gastos, formas), "Nenhum gasto neste mês ainda.")
    }

    Secao("Assinaturas x avulsos", "Pelo tipo de gasto Assinatura.") {
        val lista = gastos.filter { it.assinatura }
        val assinaturas = lista.sumOf { it.valor }
        Duas("Assinaturas", assinaturas, CorAssinatura, "Avulsos", gasto - assinaturas, CorVariavel)
        MetaDaSecao(metas, "assinaturas")
        DobraLancamentos(lista)
    }

    Secao("Gastos fixos x variáveis", "Pelo tipo de gasto Fixo.") {
        val fixo = gastos.filter { it.fixo }.sumOf { it.valor }
        Duas("Fixos", fixo, CorFixo, "Variáveis", gasto - fixo, CorVariavel)
        MetaDaSecao(metas, "fixos")
        DobraLancamentos(gastos.filter { it.fixo })
    }

    Secao("Essenciais x supérfluos", "Pelo tipo de gasto Supérfluo.") {
        val sup = gastos.filter { it.superfluo }.sumOf { it.valor }
        Duas("Supérfluos", sup, CorSuperfluo, "Essenciais", gasto - sup, VerdeBom)
        MetaDaSecao(metas, "superfluos")
        DobraLancamentos(gastos.filter { it.superfluo })
    }

    FaturasParceladas(mes, gastos, formas, metas)
    GanhosDoMes(t, todas)
    GanhosXGastos(mes, t, saldos, todas, formas)
    InvestimentosDoMes(mes, t, caixinhas)
}

/** A barra da meta ligada ao indicador, se ela existir no mês. */
@Composable
private fun MetaDaSecao(metas: MetasDoMes, vararg tipos: String) = metas.porTipo(*tipos).forEach { ConteudoMeta(it, Modifier.padding(top = 4.dp)) }

@Composable
private fun FiqueDeOlho(banco: Banco, mes: YearMonth, saldos: Saldos, cats: Map<Long, Categoria>) {
    val v = App.versao
    if (mes <= YearMonth.of(PRIMEIRO_ANO, 1)) {
        Secao("Fique de olho") { Vazio("Janeiro não tem mês anterior em $PRIMEIRO_ANO para comparar.") }
        return
    }
    val antes = mes.minusMonths(1)
    val hoje = hoje()
    val c = remember(mes, v, hoje) { Comparacao(banco, mes, saldos, hoje) }
    val nomeAntes = MESES[antes.monthValue - 1].lowercase()
    val sub = if (c.corrente) "Até hoje, comparado com $nomeAntes até o mesmo dia." else "Comparado com $nomeAntes."
    Secao("Fique de olho", sub) {
        val agora = c.agora.gastos.groupBy { it.categoriaId }.mapValues { e -> e.value.sumOf { it.valor } }
        val antigo = c.anterior.gastos.groupBy { it.categoriaId }.mapValues { e -> e.value.sumOf { it.valor } }
        LinhaVariacao("Saldo", null, c.saldo, c.saldoAntes, true, subirBom = true)
        // O saque melhora o saldo sem ser ganho: sem o aviso, a comparação enganaria.
        avisoDoSaque(c.agora)?.let { Text("O saldo i${it.drop(1)}.", fontSize = 12.sp, color = Suave) }
        LinhaVariacao("Recebido", null, c.agora.recebido, c.anterior.recebido, true, subirBom = true)
        LinhaVariacao("Gasto total", null, c.agora.gasto, c.anterior.gasto, true)
        val difs = (agora.keys + antigo.keys).map { id ->
            Triple(id, agora[id] ?: 0L, antigo[id] ?: 0L)
        }.filter { it.second != it.third }
        val subiram = difs.filter { it.second > it.third }.sortedByDescending { it.second - it.third }.take(3)
        val cairam = difs.filter { it.second < it.third }.sortedByDescending { it.third - it.second }.take(2)
        if (subiram.isEmpty() && cairam.isEmpty()) {
            Vazio("Nenhuma categoria mudou em relação a $nomeAntes.")
        } else {
            (subiram + cairam).forEach { (id, a, b) ->
                val cat = id?.let { cats[it] }
                LinhaVariacao(cat?.nome ?: "Sem categoria", cor(cat?.cor ?: SEM_COR), a, b, false)
            }
        }
    }
}

/** Uma linha "▲ Nome  +R$ 120,00 (+35%)": nos gastos subir é vermelho e cair é verde; com [subirBom], o contrário. */
@Composable
private fun LinhaVariacao(nome: String, ponto: Color?, agora: Long, antes: Long, destaque: Boolean, subirBom: Boolean = false) {
    val dif = agora - antes
    val c = when {
        dif != 0L -> if ((dif > 0) == subirBom) VerdeBom else Vermelho
        else -> Suave
    }
    val seta = when {
        dif > 0 -> "▲"
        dif < 0 -> "▼"
        else -> "="
    }
    // De zero ou de um valor negativo não há porcentagem que faça sentido.
    val p = if (antes <= 0L) (if (antes == 0L && agora > 0) "novo" else "") else pct(abs(dif).toDouble() / antes).let { (if (dif >= 0) "+" else "−") + it }
    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        if (ponto != null) {
            Ponto(ponto)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            nome, Modifier.weight(1f), fontSize = if (destaque) 15.sp else 13.sp,
            fontWeight = if (destaque) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(
            "$seta ${if (dif >= 0) "+" else "−"}${Dinheiro.txt(abs(dif))}", fontSize = 13.sp, color = c,
            fontWeight = FontWeight.Medium
        )
        Text(p, fontSize = 12.sp, color = c, textAlign = TextAlign.End, modifier = Modifier.width(52.dp))
    }
}

@Composable
private fun FaturasParceladas(mes: YearMonth, gastos: List<Lanc>, formas: Map<Long, Item>, metas: MetasDoMes) {
    val credito = gastos.filter { l -> l.formaId?.let { formas[it] }?.let { ehCredito(it.nome) } == true }.sumOf { it.valor }
    val parceladas = parceladas(gastos)
    val futuro = parcelasFuturas(gastos)
    Secao("Faturas do cartão e parceladas", "Parcelas que ainda vêm, pela Parcela/De dos gastos deste mês.") {
        Row {
            Kpi("No crédito neste mês", Dinheiro.txt(credito), Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Kpi("Parcelas que ainda vêm", Dinheiro.txt(futuro), Modifier.weight(1f), if (futuro > 0) CorGasto else Texto)
        }
        MetaDaSecao(metas, "fatura", "parcelas")
        if (parceladas.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Vazio("Nenhuma compra parcelada neste mês.")
            return@Secao
        }
        // Quanto cai em cada mês seguinte.
        val porMes = sortedMapOf<YearMonth, Long>()
        parceladas.forEach { l ->
            for (k in 1..(l.de!! - l.parcela!!)) {
                val m = mes.plusMonths(k.toLong())
                porMes[m] = (porMes[m] ?: 0L) + l.valor
            }
        }
        Subtitulo("Nos próximos meses")
        // Mês a mês até o último ano que aparece no app; o que passa dele, somado.
        val ultimo = anosDoApp().last
        porMes.filterKeys { it.year <= ultimo }.forEach { (m, valor) -> LinhaValor(nomeMes(m), Dinheiro.txt(valor)) }
        val depois = porMes.filterKeys { it.year > ultimo }.values.sum()
        if (depois > 0) LinhaValor("Depois de $ultimo", Dinheiro.txt(depois))
        Subtitulo("Compras parceladas")
        parceladas.sortedByDescending { (it.de!! - it.parcela!!) * it.valor }.forEach { l ->
            val p = l.parcela!!
            val d = l.de!!
            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(l.descricao, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "$p/$d · ${Dinheiro.txt(l.valor)} por mês", fontSize = 12.sp, color = Suave,
                        modifier = Modifier.padding(top = 1.dp)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Dinheiro.txt((d - p) * l.valor), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("faltam ${d - p}", fontSize = 12.sp, color = Suave)
                }
            }
        }
    }
}

// ---------------- Detalhe de uma categoria ----------------

@Composable
private fun DetalheCategoria(
    banco: Banco, mes: YearMonth, id: Long, cats: Map<Long, Categoria>, formas: Map<Long, Item>
) {
    val v = App.versao
    val todos = remember(mes, v) { banco.lancamentos(mes).filter { it.tipo == "gasto" } }
    val subs = remember(v) { banco.subcategorias(true).associateBy { it.id } }
    val lista = todos.filter { (it.categoriaId ?: -1L) == id }
    val c = cats[id]
    val total = lista.sumOf { it.valor }
    val doMes = todos.sumOf { it.valor }
    Secao(c?.nome ?: "Categoria", nomeMes(mes)) {
        Row {
            Kpi("Gasto na categoria", Dinheiro.txt(total), Modifier.weight(1f), cor(c?.cor))
            Spacer(Modifier.width(8.dp))
            Kpi("Do gasto do mês", if (doMes > 0) pct(total.toDouble() / doMes) else "—", Modifier.weight(1f))
        }
    }
    val metas = remember(mes, v) { metasDoMes(banco, mes).daCategoria(id, subs.values.filter { it.categoriaId == id }.map { it.id }.toSet()) }
    if (metas.isNotEmpty()) Secao("Metas") { metas.forEach { ConteudoMeta(it) } }
    if (lista.isNotEmpty()) Secao("Números do mês") {
        GradeKpis(listOf(Triple("Maior gasto", Dinheiro.txt(lista.maxOf { it.valor }), Texto), Triple("Média por lançamento", Dinheiro.txt(total / lista.size), Texto)))
    }
    Secao("Por subcategoria") {
        val ordem = subs.values.filter { it.categoriaId == id }.map { it.id }
        val fatias = lista.groupBy { it.subId }.map { (sid, ls) ->
            val i = ordem.indexOf(sid).let { if (it < 0) PALETA.size - 1 else it }
            Fatia(sid?.let { subs[it]?.nome } ?: "Sem subcategoria", PALETA[i % PALETA.size], ls.sumOf { it.valor })
        }.sortedByDescending { it.valor }
        Rosca(fatias, "Nenhum gasto nesta categoria no mês.")
    }
    Secao("Por forma de pagamento") {
        Rosca(porForma(lista, formas), "Nenhum gasto nesta categoria no mês.")
    }
    if (lista.isNotEmpty()) Secao("Perfil dos gastos") {
        listOf(
            Triple("Assinaturas", lista.filter { it.assinatura }, CorAssinatura), Triple("Fixos", lista.filter { it.fixo }, CorFixo),
            Triple("Supérfluos", lista.filter { it.superfluo }, CorSuperfluo)
        ).forEach { (nome, ls, c) ->
            val valor = ls.sumOf { it.valor }
            LinhaLegenda(nome, c, valor, total)
            BarraMeta(valor.toDouble() / total, c, nome)
            Spacer(Modifier.height(6.dp))
        }
    }
    Secao("Lançamentos", if (lista.isEmpty()) null else "${lista.size} ${if (lista.size == 1) "lançamento" else "lançamentos"}") {
        if (lista.isEmpty()) Vazio("Nenhum gasto nesta categoria no mês.")
        lista.forEachIndexed { i, l ->
            if (i > 0) HorizontalDivider(color = Linha, thickness = 1.dp)
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(l.descricao, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(detalhes(l), fontSize = 12.sp, color = Suave, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(8.dp))
                Text(Dinheiro.txt(l.valor), fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

// ---------------- Aba Ano ----------------

@Composable
private fun AbaAno(banco: Banco, cats: Map<Long, Categoria>, qual: Int) {
    val v = App.versao
    val ano = remember(qual, v) { banco.lancamentosDoAno(qual) }
    val saldos = remember(qual, v) { saldosDoAno(banco, qual) }
    val porMes = saldos.meses
    val t = remember(ano) { Totais(ano) }
    val rec = LongArray(12) { porMes[it].recebido }
    val gas = LongArray(12) { porMes[it].gasto }
    val meses = (0 until 12).filter { !porMes[it].vazio }
    val saldo = saldos.saldo(YearMonth.of(qual, 12))
    val caixinhas = remember(v) { resumoCaixinhas(banco) }
    val metas = remember(qual, v) {
        val c = Cadastros(banco, qual)
        (1..12).map { m -> YearMonth.of(qual, m).let { mes -> calcularMetas(c, mes, ano.filter { it.mes == mes }, banco.emprestimos(mes)) } }
    }
    // Meses que ainda vêm depois do último com lançamento.
    val faltam = if (meses.isEmpty()) 0 else 11 - meses.last()

    Secao("Resumo do ano") {
        Resumo(banco, "Saldo do ano", YearMonth.of(qual, 1), saldos.inicio, saldo, t, saldos.informado)
        if (meses.isNotEmpty()) {
            // Média dos meses com lançamento, aplicada aos meses que faltam depois do último.
            val projetado = saldo + t.semSaques / meses.size * faltam
            Kpi(
                "Saldo projetado até dezembro", Dinheiro.txt(projetado), Modifier.fillMaxWidth().padding(top = if (t.depositado > 0) 8.dp else 0.dp),
                if (projetado < 0) Vermelho else VerdeBom
            )
        }
        if (meses.isNotEmpty()) Text(
            "Projeção pela média do que cada mês somou ao saldo, em ${meses.size} ${if (meses.size == 1) "mês" else "meses"} com lançamentos" +
                (if (t.resgatado > 0) ", sem contar os saques." else ".") +
                if (t.depositado > 0) " No mesmo ritmo, você terá guardado ${Dinheiro.txt(t.depositado + t.depositado / meses.size * faltam)}" +
                    (if (t.recebido > 0) " (${pct(t.depositado.toDouble() / t.recebido)} do que recebe)." else ".") else "",
            fontSize = 12.sp, color = Suave, modifier = Modifier.padding(top = 8.dp)
        )
    }

    Secao("Evolução mês a mês") {
        if (meses.isEmpty()) {
            Vazio("Aparece quando houver meses com lançamentos.")
            return@Secao
        }
        val maximo = maxOf(rec.max(), gas.max(), 1L)
        val barras = crescer()
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .then(barras.modifier)
        ) {
            val grupo = size.width / 12f
            val barra = grupo * 0.32f
            for (i in 0 until 12) {
                val x = grupo * i + grupo * 0.16f
                val hr = size.height * rec[i] / maximo * barras.parte
                val hg = size.height * gas[i] / maximo * barras.parte
                drawRect(CorGanho, Offset(x, size.height - hr), Size(barra, hr))
                drawRect(CorGasto, Offset(x + barra + 2f, size.height - hg), Size(barra, hg))
            }
        }
        RotulosMeses()
        Row(Modifier.padding(top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Ponto(CorGanho); Text(" Recebido", fontSize = 12.sp, color = Suave)
            Spacer(Modifier.width(14.dp))
            Ponto(CorGasto); Text(" Gasto", fontSize = 12.sp, color = Suave)
        }
        Row(Modifier.padding(vertical = 4.dp)) {
            Text("Mês", Modifier.width(48.dp), fontSize = 12.sp, color = Suave)
            Text("Recebido", Modifier.weight(1f), fontSize = 12.sp, color = Suave, textAlign = TextAlign.End)
            Text("Gasto", Modifier.weight(1f), fontSize = 12.sp, color = Suave, textAlign = TextAlign.End)
            Text("Saldo", Modifier.weight(1f), fontSize = 12.sp, color = Suave, textAlign = TextAlign.End)
        }
        val ajudas = saldos.meses.indices.map { saldos.ajuda(YearMonth.of(qual, it + 1)) != null }
        meses.forEach { i ->
            HorizontalDivider(color = Linha, thickness = 1.dp)
            val s = saldos.saldo(YearMonth.of(qual, i + 1))
            Row(Modifier.then(if (ajudas[i]) Modifier.background(AmareloFundo) else Modifier).padding(vertical = 6.dp)) {
                Text(CURTOS[i] + if (ajudas[i]) " 🔔" else "", Modifier.width(48.dp), maxLines = 1, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(Dinheiro.txt(rec[i]), Modifier.weight(1f), fontSize = 12.sp, textAlign = TextAlign.End)
                Text(Dinheiro.txt(gas[i]), Modifier.weight(1f), fontSize = 12.sp, textAlign = TextAlign.End)
                Text(
                    Dinheiro.txt(s), Modifier.weight(1f), fontSize = 12.sp, textAlign = TextAlign.End,
                    color = if (s < 0) Vermelho else VerdeBom, fontWeight = FontWeight.Medium
                )
            }
        }
        if (meses.any { ajudas[it] }) Text("🔔 Só fecha com a sobra do mês anterior ou um saque.", fontSize = 12.sp, color = Suave, modifier = Modifier.padding(top = 6.dp))
    }

    CustoFixoNoAno(porMes)
    CategoriasNoAno(t.gastos, cats)
    PlacarDasMetas(metas)
    CaixinhasNoAno(caixinhas, qual)
}

@Composable
private fun CategoriasNoAno(gastos: List<Lanc>, cats: Map<Long, Categoria>) {
    var sel by rememberSaveable { mutableStateOf<Long?>(null) }
    var modo by rememberSaveable { mutableStateOf("barras") }
    Secao("Gastos por categoria em cada mês", if (gastos.isEmpty()) null else "Toque numa categoria para ver os 12 meses dela.") {
        if (gastos.isEmpty()) {
            Vazio("Aparece quando houver gastos lançados.")
            return@Secao
        }
        val chave = { l: Lanc -> l.categoriaId ?: -1L }
        val ordem = gastos.groupBy(chave).mapValues { e -> e.value.sumOf { it.valor } }.entries.sortedByDescending { it.value }
        val porMes = Array<Map<Long, Long>>(12) { m -> gastos.filter { it.mes.monthValue == m + 1 }.groupBy(chave).mapValues { e -> e.value.sumOf { it.valor } } }
        val maximo = maxOf(porMes.maxOf { it.values.sum() }, 1L)
        val corDe = { id: Long -> cor(cats[id]?.cor ?: SEM_COR) }
        Seletor(listOf("barras" to "Barras", "mapa" to "Mapa de calor"), modo, { Destaque }) { modo = it }
        Spacer(Modifier.height(12.dp))
        if (modo == "mapa") MapaDeCalor(ordem.map { it.key }, porMes, { cats[it]?.nome ?: "Sem categoria" }, corDe, sel) { sel = if (sel == it) null else it }
        else {
            val barras = crescer()
            // Categoria escolhida em cor cheia; as outras quase somem.
            val apagada by animateFloatAsState(if (sel == null) 1f else 0.18f, Ritmo.cor(), label = "apagada")
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .then(barras.modifier)
            ) {
                val grupo = size.width / 12f
                val barra = grupo * 0.6f
                for (m in 0 until 12) {
                    var topo = size.height
                    ordem.forEach { (id, _) ->
                        val valor = porMes[m][id] ?: 0L
                        if (valor > 0) {
                            val h = size.height * valor / maximo * barras.parte
                            topo -= h
                            val a = if (sel == id) 1f else apagada
                            drawRect(corDe(id), Offset(grupo * m + grupo * 0.2f, topo), Size(barra, h), alpha = a)
                        }
                    }
                }
            }
            RotulosMeses()
        }
        Spacer(Modifier.height(8.dp))
        val total = ordem.sumOf { it.value }
        ordem.forEach { (id, valor) ->
            val ativo = sel == id
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (ativo) Leve else Color.Transparent)
                    .clickable { sel = if (ativo) null else id }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Ponto(corDe(id))
                Spacer(Modifier.width(6.dp))
                Text(cats[id]?.nome ?: "Sem categoria", Modifier.weight(1f), fontSize = 13.sp, fontWeight = if (ativo) FontWeight.Bold else FontWeight.Normal)
                Text(Dinheiro.txt(valor), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(pct(valor.toDouble() / total), fontSize = 12.sp, color = Suave, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
                // Setinha: mostra que dá para tocar e abrir os 12 meses da categoria.
                Text(
                    if (ativo) "▴" else "▾", fontSize = 16.sp, color = if (ativo) DestaqueTexto else Suave,
                    textAlign = TextAlign.End, modifier = Modifier.width(22.dp)
                )
            }
            AnimatedVisibility(ativo, enter = expandVertically(Ritmo.lugar()) + fadeIn(Ritmo.lugar()), exit = shrinkVertically(Ritmo.lugar()) + fadeOut(Ritmo.cor())) {
                Column(Modifier.padding(start = 20.dp, end = 4.dp, bottom = 6.dp)) {
                    for (m in 0 until 12) {
                        val x = porMes[m][id] ?: 0L
                        if (x > 0) LinhaValor(MESES[m], Dinheiro.txt(x))
                    }
                }
            }
        }
    }
}

// ---------------- Peças ----------------

fun porCategoria(gastos: List<Lanc>, cats: Map<Long, Categoria>): List<Fatia> =
    gastos.groupBy { it.categoriaId }.map { (id, ls) ->
        val c = id?.let { cats[it] }
        Fatia(c?.nome ?: "Sem categoria", c?.cor ?: SEM_COR, ls.sumOf { it.valor }, id ?: -1L)
    }.sortedByDescending { it.valor }

private fun porForma(gastos: List<Lanc>, formas: Map<Long, Item>): List<Fatia> =
    gastos.groupBy { it.formaId }.map { (id, ls) ->
        val f = id?.let { formas[it] }
        Fatia(f?.nome ?: "Sem forma", f?.cor ?: SEM_COR, ls.sumOf { it.valor }, id ?: -1L)
    }.sortedByDescending { it.valor }

/** Barra dividida em dois lados, com legenda (valor e %). */
@Composable
private fun Duas(rotA: String, a: Long, corA: Color, rotB: String, b: Long, corB: Color) {
    val total = a + b
    if (total <= 0L) {
        Vazio("Nenhum gasto neste mês ainda.")
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(RoundedCornerShape(7.dp))
            .abrindo()
    ) {
        if (a > 0) Box(
            Modifier
                .weight(a.toFloat())
                .fillMaxHeight()
                .background(corA)
        )
        if (b > 0) Box(
            Modifier
                .weight(b.toFloat())
                .fillMaxHeight()
                .background(corB)
        )
    }
    Spacer(Modifier.height(8.dp))
    LinhaLegenda(rotA, corA, a, total)
    LinhaLegenda(rotB, corB, b, total)
}

@Composable
fun LinhaLegenda(nome: String, c: Color, valor: Long, total: Long) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Ponto(c)
        Spacer(Modifier.width(6.dp))
        Text(nome, Modifier.weight(1f), fontSize = 13.sp)
        Text(Dinheiro.txt(valor), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Text(pct(valor.toDouble() / total), fontSize = 12.sp, color = Suave, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
    }
}

@Composable
fun RotulosMeses() {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        INICIAIS.forEach { Text(it, Modifier.weight(1f), fontSize = 11.sp, color = Suave, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun LinhaValor(rotulo: String, valor: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(rotulo, Modifier.weight(1f), fontSize = 13.sp)
        Text(valor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Subtitulo(texto: String) {
    Text(texto, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Suave, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
}
