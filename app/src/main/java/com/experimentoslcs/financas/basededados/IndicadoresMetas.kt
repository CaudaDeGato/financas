package com.experimentoslcs.financas.basededados

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.YearMonth
import kotlin.math.abs

// Indicadores iguais aos do M3, na interface do Finanças.

// ---------------- Mês ----------------

@Composable
fun MetasNosIndicadores(m: MetasDoMes) = Secao("Metas do mês") {
    if (m.linhas.isEmpty()) return@Secao Vazio("Nenhuma meta neste mês. Defina na aba Metas.")
    TopoMetas(m)
    GRUPOS_METAS.forEach { (titulo, tipos) ->
        val linhas = m.porTipo(*tipos.toTypedArray())
        if (linhas.isNotEmpty()) Dobra("$titulo (${linhas.count { it.cumprida }} de ${linhas.size})") { linhas.forEach { ConteudoMeta(it) } }
    }
}

@Composable
fun DobraLancamentos(lista: List<Lanc>) {
    if (lista.isEmpty()) return
    val n = lista.size
    Dobra("Ver $n ${if (n == 1) "lançamento" else "lançamentos"}") {
        lista.sortedByDescending { it.valor }.forEachIndexed { i, l ->
            if (i > 0) HorizontalDivider(color = Linha, thickness = 1.dp)
            LinhaDois(l.descricao, detalhes(l), Dinheiro.txt(l.valor))
        }
    }
}

/** Nome com detalhe embaixo e valor à direita. */
@Composable
private fun LinhaDois(nome: String, sub: String, valor: String, c: Color = Texto) = Row(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f).padding(end = 8.dp)) {
        Text(nome, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, fontSize = 12.sp, color = Suave, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Text(valor, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c)
}

@Composable
fun GanhosDoMes(t: Totais, cats: Map<Long, Categoria>) = Secao("Ganhos do mês") {
    if (t.ganhos.isEmpty()) return@Secao Vazio("Nenhum ganho neste mês ainda.")
    val fatias = porCategoria(t.ganhos, cats)
    val beneficios = t.ganhos.filter { l -> cats[l.categoriaId]?.let { ehBeneficio(it.nome) } == true }.sumOf { it.valor }
    val livre = App.mostra(ItemIndicador.RENDA_LIVRE)
    val numeros = listOfNotNull(
        if (App.mostra(ItemIndicador.FONTE_PRINCIPAL)) Triple("Fonte principal", fatias.first().nome, Texto) else null,
        if (livre) Triple("Renda livre", Dinheiro.txt(t.recebido - beneficios), Texto) else null
    )
    if (numeros.isNotEmpty()) {
        GradeKpis(numeros)
        Spacer(Modifier.height(4.dp))
    }
    Rosca(fatias, "")
    if (livre) Text("Renda livre: o recebido sem os Benefícios.", fontSize = 12.sp, color = Suave, modifier = Modifier.padding(top = 6.dp))
}

@Composable
fun GanhosXGastos(mes: YearMonth, t: Totais, saldos: Saldos, cats: Map<Long, Categoria>, formas: Map<Long, Item>) = Secao(
    "Ganhos x gastos", "Para onde foi o dinheiro do mês: " + origemDoDinheiro(mes, t, saldos.anterior(mes), saldos.informado)
) {
    val saldo = saldos.saldo(mes)
    val anterior = saldos.anterior(mes)
    if (t.recebido <= 0) return@Secao Vazio("Aparece quando houver um ganho no mês.")
    val renda = t.recebido.toDouble()
    // Cada real entra numa parte só: guardado, fixo, supérfluo e o resto, nesta ordem.
    val g = t.gastos
    val fixos = g.filter { it.fixo }.sumOf { it.valor }
    val superfluos = g.filter { it.superfluo && !it.fixo }.sumOf { it.valor }
    val partes = listOf(
        Triple("Faltou antes", maxOf(0L, -anterior), CorGasto),
        Triple("Guardado", t.depositado, CorInvestimento),
        Triple("Fixos", fixos, CorFixo),
        Triple("Supérfluos", superfluos, CorSuperfluo),
        Triple("Outros gastos", t.gasto - fixos - superfluos, Color(0xFF78909C)),
        Triple("Saldo", maxOf(0L, saldo), CorGanho)
    ).filter { it.second > 0 }
    val total = partes.sumOf { it.second }
    Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).abrindo()) {
        partes.forEach { (_, v, c) ->
            Box(Modifier.weight(v.toFloat()).fillMaxHeight().background(c))
        }
    }
    Spacer(Modifier.height(10.dp))
    partes.forEach { (nome, v, c) -> LinhaLegenda(nome, c, v, maxOf(total, t.recebido)) }
    if (saldo < 0) Text(
        "Faltou ${Dinheiro.txt(-saldo)}: saiu mais do que entrou.", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Vermelho,
        modifier = Modifier.padding(top = 4.dp)
    )
    Spacer(Modifier.height(12.dp))
    val reembolsos = t.ganhos.filter { l -> cats[l.categoriaId]?.let { ehReembolso(it.nome) } == true }.sumOf { it.valor }
    val beneficios = t.ganhos.filter { l -> cats[l.categoriaId]?.let { ehBeneficio(it.nome) } == true }.sumOf { it.valor }
    val comida = g.filter { l -> cats[l.categoriaId]?.let { ehAlimentacao(it.nome) } == true }.sumOf { it.valor }
    val credito = g.filter { l -> formas[l.formaId]?.let { ehCredito(it.nome) } == true }.sumOf { it.valor }
    val comprometida = (t.gasto + t.depositado) / renda
    val numeros = listOfNotNull(
        Triple("Renda comprometida", pct(comprometida), if (comprometida > 1) Vermelho else Texto),
        Triple("Taxa de investimento", pct(t.depositado / renda), Texto),
        Triple("Fixos sobre a renda", pct(fixos / renda), Texto),
        Triple("Supérfluos sobre a renda", pct(g.filter { it.superfluo }.sumOf { it.valor } / renda), Texto),
        Triple("Peso da fatura", pct(credito / renda), Texto),
        Triple("Parcelas futuras", pct(parcelasFuturas(g) / renda), Texto),
        if (reembolsos > 0) Triple("Gasto menos reembolsos", Dinheiro.txt(t.gasto - reembolsos), Texto) else null,
        if (beneficios > 0 && comida > 0 && App.mostra(ItemIndicador.COMIDA_BENEFICIOS)) Triple("Comida paga pelos Benefícios", pct(minOf(1.0, beneficios.toDouble() / comida)), Texto) else null
    )
    GradeKpis(numeros)
}

/** Indicadores pequenos, dois por linha e da mesma altura. */
@Composable
fun GradeKpis(itens: List<Triple<String, String, Color>>) = itens.chunked(2).forEach { par ->
    Row(Modifier.padding(bottom = 8.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        par.forEach { (rotulo, valor, c) -> Kpi(rotulo, valor, Modifier.weight(1f).fillMaxHeight(), c) }
        if (par.size == 1 && itens.size > 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
fun InvestimentosDoMes(mes: YearMonth, t: Totais, r: ResumoCaixinhas) = Secao("Investimentos do mês") {
    if (t.investimentos.isEmpty()) return@Secao Vazio("Nenhum depósito ou resgate neste mês.")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Kpi("Depositado", Dinheiro.txt(t.depositado), Modifier.weight(1f), VerdeBom)
        Kpi("Resgatado", Dinheiro.txt(t.resgatado), Modifier.weight(1f))
    }
    val doMes = r.lista.filter { it.depositado(mes) > 0 || it.resgatado(mes) > 0 }
    if (doMes.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        doMes.forEachIndexed { i, s ->
            if (i > 0) HorizontalDivider(color = Linha, thickness = 1.dp)
            val liquido = s.depositado(mes) - s.resgatado(mes)
            // Vermelho só quando a Reserva diminui.
            LinhaDois(
                s.x.nome, "Saldo no fim do mês: ${Dinheiro.txt(s.saldo(mes))}", (if (liquido < 0) "−" else "+") + Dinheiro.txt(abs(liquido)),
                if (liquido < 0 && s.x.reserva) Vermelho else Texto
            )
        }
    }
}

// ---------------- Ano ----------------

@Composable
fun CustoFixoNoAno(porMes: List<Totais>) = Secao("Custo fixo no ano", "Gastos do tipo Fixo em cada mês.") {
    val fixos = porMes.map { t -> t.gastos.filter { it.fixo }.sumOf { it.valor } }
    val meses = (0 until 12).filter { !porMes[it].vazio }
    if (meses.isEmpty() || fixos.sum() == 0L) return@Secao Vazio("Aparece quando houver gastos do tipo Fixo.")
    Linha(meses.map { it to fixos[it] }, CorFixo)
    RotulosMeses()
    val a = fixos[meses.first()]
    val b = fixos[meses.last()]
    if (meses.size > 1) {
        val dif = b - a
        Spacer(Modifier.height(12.dp))
        Kpi(
            "De ${MESES[meses.first()].lowercase()} a ${MESES[meses.last()].lowercase()}",
            when {
                dif == 0L -> "Ficou igual"
                else -> (if (dif > 0) "Subiu " else "Caiu ") + Dinheiro.txt(abs(dif)) + if (a > 0) " (${pct(abs(dif).toDouble() / a)})" else ""
            },
            Modifier.fillMaxWidth(), if (dif > 0) Vermelho else if (dif < 0) VerdeBom else Texto
        )
    }
}

/** Linha com um ponto por mês, alinhada às iniciais dos 12 meses. */
@Composable
private fun Linha(pontos: List<Pair<Int, Long>>, base: Color, qual: Any = "") {
    val c = base
    val fundo = Cartao
    Canvas(Modifier.fillMaxWidth().height(96.dp).abrindo(qual)) {
        val maximo = maxOf(pontos.maxOf { it.second }, 1L)
        val minimo = minOf(pontos.minOf { it.second }, 0L)
        val margem = 6.dp.toPx()
        val altura = size.height - 2 * margem
        val lugares = pontos.map { (m, v) ->
            Offset(size.width / 12f * (m + 0.5f), margem + altura * (1f - (v - minimo).toFloat() / (maximo - minimo)))
        }
        val caminho = Path().apply { lugares.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        drawPath(caminho, c, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        lugares.forEach { drawCircle(fundo, 5.dp.toPx(), it); drawCircle(c, 4.dp.toPx(), it) }
    }
}

/** Uma linha por categoria e um quadrado por mês; quanto mais forte a cor, maior o gasto. */
@Composable
fun MapaDeCalor(ordem: List<Long>, porMes: Array<Map<Long, Long>>, nome: (Long) -> String, corDe: (Long) -> Color, sel: Long?, aoTocar: (Long) -> Unit) {
    val vazio = Neutro
    LinhaDeQuadros(null) { m ->
        Text(INICIAIS[m], Modifier.fillMaxWidth(), fontSize = 11.sp, color = Suave, textAlign = TextAlign.Center)
    }
    ordem.forEach { id ->
        val maximo = porMes.maxOf { it[id] ?: 0L }
        LinhaDeQuadros(nome(id), destacada = sel == id, aoTocar = { aoTocar(id) }) { m ->
            val v = porMes[m][id] ?: 0L
            Quadro(if (v <= 0) vazio else corDe(id).copy(alpha = 0.15f + 0.85f * v / maximo))
        }
    }
    Text(
        "Quanto mais forte a cor, maior o gasto daquela categoria no mês.", fontSize = 12.sp, color = Suave,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun LinhaDeQuadros(
    nome: String?, sub: String? = null, destacada: Boolean = false, aoTocar: (() -> Unit)? = null, quadro: @Composable (Int) -> Unit
) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).then(if (destacada) Modifier.background(Leve) else Modifier)
        .then(if (aoTocar != null) Modifier.clickable(onClick = aoTocar) else Modifier).padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    Column(Modifier.width(112.dp).padding(horizontal = 4.dp)) {
        if (nome != null) Text(nome, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (sub != null) Text(sub, fontSize = 11.sp, color = Suave, maxLines = 1)
    }
    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) { for (m in 0 until 12) Box(Modifier.weight(1f)) { quadro(m) } }
}

@Composable
private fun Quadro(c: Color) = Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(3.dp)).background(c))

@Composable
fun PlacarDasMetas(meses: List<MetasDoMes>) = Secao("Placar das metas") {
    // Cada meta com a situação dela em cada mês; só entram meses com lançamentos.
    val metas = meses.flatMap { m -> m.linhas.map { it.meta.id to it } }.groupBy({ it.first }, { it.second })
    if (metas.isEmpty()) return@Secao Vazio("Nenhuma meta definida ainda.")
    LinhaDeQuadros(null) { m ->
        Text(INICIAIS[m], Modifier.fillMaxWidth(), fontSize = 11.sp, color = Suave, textAlign = TextAlign.Center)
    }
    val ordemTipos = GRUPOS_METAS.flatMap { it.second }
    metas.entries.sortedBy { ordemTipos.indexOf(it.value.first().meta.tipo) }.forEach { (id, linhas) ->
        val contam = linhas.filter { it.estado != Estado.SemDados }
        val sub = if (contam.isEmpty()) "sem dados" else pct(contam.count { it.cumprida }.toDouble() / contam.size) + " cumprida"
        LinhaDeQuadros(linhas.first().nome, sub) { m ->
            val l = meses[m].linhas.firstOrNull { it.meta.id == id }
            Quadro(if (l == null || l.estado == Estado.SemDados) Neutro else corEstado(l.estado))
        }
    }
    Spacer(Modifier.height(10.dp))
    listOf(
        VerdeBom to "Cumprida", CorAtencao to "Perto do teto (conta como cumprida)",
        Vermelho to "Estourou"
    ).forEach { (c, texto) ->
        Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Ponto(c)
            Text(texto, Modifier.padding(start = 8.dp), fontSize = 12.sp, color = Suave)
        }
    }
}

@Composable
fun CaixinhasNoAno(r: ResumoCaixinhas, ano: Int) = Secao(
    "Cofrinhos no ano", if (ano > r.ate.year) null else "Saldo no fim de cada mês, até ${MESES[(if (ano < r.ate.year) 12 else r.ate.monthValue) - 1].lowercase()}."
) {
    if (ano > r.ate.year) return@Secao Vazio("Aparece quando $ano começar.")
    // O ano que já acabou mostra os 12 meses e o saldo de dezembro; alvo e previsão são só do ano corrente.
    val corrente = ano == r.ate.year
    val ate = if (corrente) r.ate else YearMonth.of(ano, 12)
    val lista = r.lista.filter { it.x.ativa || it.usada }.filter { it.usada || it.alvo != null }
    if (lista.isEmpty()) return@Secao Vazio("Aparece quando houver depósitos num cofrinho.")
    lista.forEachIndexed { i, s ->
        if (i > 0) Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ponto(CorInvestimento)
            Text(s.x.nome, Modifier.weight(1f).padding(horizontal = 8.dp), fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(Dinheiro.txt(s.saldo(ate)), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        if (corrente && s.x.reserva && r.gastoMedio != null && r.gastoMedio > 0) Text(
            "Cobre ${String.format(LOCAL, "%.1f", maxOf(0L, s.atual).toDouble() / r.gastoMedio)} meses de gastos.",
            fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)
        )
        Spacer(Modifier.height(8.dp))
        Linha((1..ate.monthValue).map { m -> m - 1 to s.saldo(YearMonth.of(ano, m)) }, CorInvestimento, "linha ${s.x.id}")
        RotulosMeses()
        if (corrente && s.alvo != null) AlvoDaCaixinha(s)
        if (corrente) s.previsao()?.let { Text(it, fontSize = 12.sp, color = Suave) }
    }
}
