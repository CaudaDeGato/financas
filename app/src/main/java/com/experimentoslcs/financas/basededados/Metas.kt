@file:OptIn(ExperimentalLayoutApi::class)

package com.experimentoslcs.financas.basededados

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth

private val DECIMAL = KeyboardOptions(keyboardType = KeyboardType.Decimal)

/** Aba Metas: metas e tetos do mês, empréstimos de teto e caixinhas. */
@Composable
fun TelaMetas(mes: YearMonth, aoMudarMes: (YearMonth) -> Unit) {
    val banco = App.banco ?: return
    var parte by rememberSaveable { mutableStateOf("metas") }
    PaginaComAno(mes, aoMudarMes, mostrarAno = parte == "metas") {
        Seletor(listOf("metas" to "🎯 Metas", "caixinhas" to "🐷 Cofrinhos"), parte, { Destaque }) { parte = it }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.deslizando(if (parte == "metas") 0 else 1)) { if (parte == "metas") Lugar("metas/$mes") { ParteMetas(banco, mes, aoMudarMes) } else Lugar("caixinhas") { ParteCaixinhas(banco) } }
    }
}

// ---------------- Peças das metas ----------------

fun corEstado(e: Estado): Color = when (e) {
    Estado.Boa -> VerdeBom
    Estado.Perto -> CorAtencao
    Estado.Ruim -> Vermelho
    Estado.SemDados -> Suave
}

/** Nome e %, barra, e usado de quanto com o que falta. */
@Composable
fun ConteudoMeta(m: LinhaMeta, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                m.nome, Modifier.weight(1f).padding(end = 8.dp), fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (m.alvo != null) Text(
                if (m.vezes) "${m.usado} de ${m.alvo}" else pct(m.fracao), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                color = if (m.estado == Estado.Perto) CorAtencaoTexto else corEstado(m.estado)
            )
        }
        Spacer(Modifier.height(6.dp))
        BarraMeta(m.fracao, corEstado(m.estado), m.meta.id)
        Spacer(Modifier.height(4.dp))
        if (m.alvo != null && !m.vezes) Text("${Dinheiro.txt(m.usado)} de ${Dinheiro.txt(m.alvo)}", fontSize = 13.sp)
        val detalhes = listOfNotNull(
            m.texto(), "só neste mês".takeIf { m.ajustada },
            "recebeu ${Dinheiro.txt(m.emprestado)}".takeIf { m.emprestado > 0 },
            "emprestou ${Dinheiro.txt(-m.emprestado)}".takeIf { m.emprestado < 0 }
        )
        Text(detalhes.joinToString(" · "), fontSize = 13.sp, color = if (m.estado == Estado.Ruim) Vermelho else Suave)
    }
}

/** Resumo do mês: metas cumpridas, quanto dá para gastar por dia e o teto do mês. */
@Composable
fun TopoMetas(m: MetasDoMes) {
    val hoje = hoje()
    val porDia = m.porDia(hoje)
    Row(Modifier.height(IntrinsicSize.Min)) {
        val altura = Modifier.weight(1f).fillMaxHeight()
        Kpi("Metas cumpridas", if (m.totais.vazio) "Sem lançamentos" else "${m.cumpridas} de ${m.linhas.size}", altura)
        val outro = when {
            porDia != null -> "Pode gastar por dia" to Dinheiro.txt(porDia)
            m.tetoDoMes != null && m.mes < YearMonth.from(hoje) -> "Por dia" to "Mês encerrado"
            else -> null
        }
        if (outro != null) {
            Spacer(Modifier.width(8.dp))
            Kpi(outro.first, outro.second, altura)
        }
    }
    m.linhaDoMes()?.let { ConteudoMeta(it, Modifier.padding(top = 4.dp)) }
}

val GRUPOS_METAS = listOf(
    "Tetos por categoria" to listOf("categoria"),
    "Tetos à parte" to METAS_A_PARTE.map { it.first },
    "Tetos por subcategoria" to listOf("subcategoria"),
    "Limite de vezes" to listOf("vezes")
)

/** Cartão com uma linha por item, separadas por divisórias. */
@Composable
private fun <T> CartaoLista(itens: List<T>, aoTocar: (T) -> Unit, linha: @Composable (T) -> Unit) {
    CartaoFaixa(null, PaddingValues(0.dp)) {
        itens.forEachIndexed { i, x ->
            if (i > 0) HorizontalDivider(color = Linha, thickness = 1.dp)
            Box(Modifier.fillMaxWidth().clickable { aoTocar(x) }.padding(horizontal = 14.dp)) { linha(x) }
        }
    }
}

@Composable
private fun Nota(texto: String, modifier: Modifier = Modifier) = Text(texto, modifier, fontSize = 13.sp, color = Suave)

// ---------------- Metas do mês ----------------

@Composable
private fun ParteMetas(banco: Banco, mes: YearMonth, aoMudarMes: (YearMonth) -> Unit) {
    val v = App.versao
    val m = remember(mes, v) { metasDoMes(banco, mes) }
    var escolherMes by remember { mutableStateOf(false) }
    var escolherTipo by remember { mutableStateOf(false) }
    var editando by remember { mutableStateOf<Meta?>(null) }
    var emprestimo by remember { mutableStateOf<Emprestimo?>(null) }

    AvisoDoAno(banco, mes.year)
    NavegaMes(mes, aoMudarMes) { escolherMes = true }
    Spacer(Modifier.height(12.dp))
    Column(Modifier.deslizando(mes)) {
        Secao("Resumo das metas") {
            if (m.linhas.isEmpty()) Vazio("Nenhuma meta neste mês. Comece por um teto para a categoria em que você mais gasta.")
            else TopoMetas(m)
        }

        GRUPOS_METAS.forEach { (titulo, tipos) ->
            val linhas = m.porTipo(*tipos.toTypedArray()).sortedBy { tipos.indexOf(it.meta.tipo) }
            if (linhas.isNotEmpty()) {
                TituloGrupo(titulo)
                CartaoLista(linhas, { editando = it.meta }) { ConteudoMeta(it) }
            }
        }
        Spacer(Modifier.height(12.dp))
        MetasDoAnoNovo(banco, mes.year)
        Botao("+ Nova meta") { escolherTipo = true }

        // Emprestar só faz sentido com dois tetos de categoria no mês.
        if (m.porTipo("categoria").size > 1 || m.emprestimos.isNotEmpty()) {
            TituloGrupo("Emprestar teto")
            Nota("O valor sai do teto de uma categoria e entra no de outra só neste mês. O teto do mês não muda.", Modifier.padding(start = 2.dp, end = 2.dp, bottom = 10.dp))
            if (m.emprestimos.isNotEmpty()) {
                CartaoLista(m.emprestimos, { emprestimo = it.e }) { e ->
                    Column(Modifier.padding(vertical = 11.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${e.de} para ${e.para}", Modifier.weight(1f).padding(end = 8.dp), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text(Dinheiro.txt(e.valeu), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                        if (e.aviso != null) Text(
                            e.aviso, fontSize = 13.sp, color = AmareloTexto,
                            modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).background(AmareloFundo).padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Botao("Emprestar teto", estilo = Estilo.Claro) { emprestimo = Emprestimo(0, mes, 0, 0, 0) }
        }
    }

    Enquanto(escolherMes) { FolhaMes(mes, anosDoApp(), { escolherMes = false }, aoMudarMes) }
    Enquanto(escolherTipo) {
        FolhaNovaMeta(banco, mes.year, { escolherTipo = false }) {
            escolherTipo = false
            editando = it
        }
    }
    Enquanto(editando) { EditorMeta(banco, it, mes) { editando = null } }
    Enquanto(emprestimo) { EditorEmprestimo(banco, it, m) { emprestimo = null } }
}

/** Uma opção da folha "Nova meta", com explicação embaixo. */
@Composable
private fun OpcaoMeta(nome: String, sub: String? = null, ponto: Color? = null, aoTocar: () -> Unit) {
    HorizontalDivider(color = Leve, thickness = 1.dp)
    Row(Modifier.fillMaxWidth().clickable(onClick = aoTocar).padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (ponto != null) {
            Ponto(ponto, 10)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(nome, fontSize = 17.sp)
            if (sub != null) Nota(sub, Modifier.padding(top = 1.dp))
        }
        Text("›", fontSize = 20.sp, color = Suave)
    }
}

/** O que ainda não tem meta, para escolher. Uma meta que só vale em outro mês abre do jeito que está. */
@Composable
private fun FolhaNovaMeta(banco: Banco, ano: Int, aoFechar: () -> Unit, aoEscolher: (Meta) -> Unit) {
    val metas = remember { banco.metas(ano) }
    val cats = remember { banco.categorias("gasto") }
    Folha(aoFechar, "Nova meta", "Escolha o que você quer acompanhar. O que já tem meta em todo mês não aparece aqui.") {
        fun semMeta(tipo: String, cat: Long? = null): Meta? {
            val m = metas.firstOrNull { it.tipo == tipo && it.categoriaId == cat } ?: return Meta(tipo = tipo, categoriaId = cat, ano = ano)
            return m.takeIf { it.padrao == null }
        }
        val livres = cats.mapNotNull { c -> semMeta("categoria", c.id)?.let { c to it } }
        if (livres.isNotEmpty()) {
            GrupoOpcoes("Teto de uma categoria")
            livres.forEach { (c, meta) -> OpcaoMeta(c.nome, ponto = cor(c.cor)) { aoEscolher(meta) } }
        }
        val aParte = METAS_A_PARTE.mapNotNull { (tipo, nome) -> semMeta(tipo)?.let { nome to it } }
        if (aParte.isNotEmpty()) {
            GrupoOpcoes("Teto à parte")
            aParte.forEach { (nome, meta) -> OpcaoMeta(nome, explicaMeta(meta.tipo)) { aoEscolher(meta) } }
        }
        GrupoOpcoes("Mais detalhada")
        OpcaoMeta("Teto de uma subcategoria") { aoEscolher(Meta(tipo = "subcategoria", ano = ano)) }
        OpcaoMeta("Limite de vezes no mês", "Ex.: no máximo 4 vezes em Restaurante e Delivery") { aoEscolher(Meta(tipo = "vezes", ano = ano)) }
    }
}

/** Centésimos de %: "12,5" vira 1250. */
private fun lerValorMeta(texto: String, vezes: Boolean): Long? = if (vezes) texto.trim().toLongOrNull() else Dinheiro.ler(texto)?.takeIf { it >= 0 }

private fun mostrarValorMeta(v: Long?, vezes: Boolean): String = when {
    v == null -> ""
    vezes -> v.toString()
    else -> Dinheiro.editavel(v).removeSuffix(",00")
}

@Composable
private fun EditorMeta(banco: Banco, m: Meta, mes: YearMonth, aoFechar: () -> Unit) {
    val ctx = LocalContext.current
    val vezes = m.tipo == "vezes"
    val porSub = m.tipo == "subcategoria" || vezes
    val subs = remember { banco.subcategorias(true).associateBy { it.id } }
    val cat = remember { banco.categorias("gasto", true).firstOrNull { it.id == m.categoriaId } }
    var pct by remember { mutableStateOf(m.pct) }
    var padrao by remember { mutableStateOf(mostrarValorMeta(m.padrao, vezes)) }
    var soMes by remember { mutableStateOf(mostrarValorMeta(m.meses[mes.monthValue], vezes)) }
    var sub1 by remember { mutableStateOf(m.sub1) }
    var sub2 by remember { mutableStateOf(m.sub2) }
    var escolhendo by remember { mutableStateOf(0) }
    val nomeDoMes = MESES[mes.monthValue - 1].lowercase()
    val titulo = when {
        cat != null -> "Teto de ${cat.nome}"
        vezes -> "Limite de vezes no mês"
        m.tipo == "subcategoria" -> "Teto de uma subcategoria"
        else -> METAS_A_PARTE.first { it.first == m.tipo }.second
    }
    val outros = m.meses.keys - mes.monthValue

    if (escolhendo > 0) {
        FolhaSubcategoria(banco, if (escolhendo == 1) sub1 else sub2, { escolhendo = 0 }) {
            if (escolhendo == 1) sub1 = it else sub2 = it
            escolhendo = 0
        }
        return
    }
    FolhaCampos(aoFechar, titulo, explicaMeta(m.tipo)) {
        if (porSub) {
            Campo("Subcategoria") { Escolha(subs[sub1]?.nome ?: "Escolher", vazio = sub1 == null) { escolhendo = 1 } }
            if (vezes) Campo("Somar com outra") {
                if (sub2 == null) Escolha("Opcional", vazio = true) { escolhendo = 2 }
                else ComLimpar({ sub2 = null }) { Escolha(subs[sub2]?.nome ?: "?") { escolhendo = 2 } }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (!vezes) {
            Seletor(listOf("valor" to "R$", "pct" to "% da renda"), if (pct) "pct" else "valor", { Destaque }) { pct = it == "pct" }
            Spacer(Modifier.height(12.dp))
        }
        val unidade = if (vezes) "vezes" else if (pct) "%" else "R$"
        val teclado = if (vezes) KeyboardOptions(keyboardType = KeyboardType.Number) else DECIMAL
        Campo("Todo mês ($unidade)") { Entrada(padrao, { padrao = it }, "sem meta", teclado) }
        Campo("Só em $nomeDoMes ($unidade)") { Entrada(soMes, { soMes = it }, "usa o de todo mês", teclado) }
        if (outros.isNotEmpty()) Text(
            "Também há valor próprio em " + outros.sorted().joinToString(", ") { MESES[it - 1].lowercase() } + "." +
                if (pct != m.pct) " Ao trocar entre R$ e %, esses valores são apagados." else "",
            fontSize = 13.sp, color = Suave, modifier = Modifier.padding(top = 10.dp)
        )
        Spacer(Modifier.height(16.dp))
        val vPadrao = lerValorMeta(padrao, vezes)
        val vMes = lerValorMeta(soMes, vezes)
        val ok = (padrao.isBlank() || vPadrao != null) && (soMes.isBlank() || vMes != null) && (vPadrao != null || vMes != null) &&
            (!porSub || sub1 != null)
        Botao("Salvar meta", ativo = ok) {
            if (vezes && sub1 == sub2) return@Botao aviso(ctx, "Escolha duas subcategorias diferentes.")
            val meses = (if (pct == m.pct) m.meses else emptyMap()) - mes.monthValue + listOfNotNull(vMes?.let { mes.monthValue to it })
            try {
                banco.salvarMeta(m.copy(sub1 = sub1, sub2 = sub2, pct = pct, padrao = vPadrao, meses = meses))
                App.mudou()
                aoFechar()
                aviso(ctx, "Meta salva")
            } catch (e: Exception) {
                aviso(ctx, "Não salvou: ${e.message}")
            }
        }
        if (m.id != 0L) {
            Spacer(Modifier.height(8.dp))
            Botao("Tirar esta meta", estilo = Estilo.Perigo) {
                banco.apagarMeta(m.id)
                App.mudou()
                aoFechar()
                aviso(ctx, "Meta tirada")
            }
        }
    }
}

@Composable
private fun EditorEmprestimo(banco: Banco, e: Emprestimo, m: MetasDoMes, aoFechar: () -> Unit) {
    val ctx = LocalContext.current
    var de by remember { mutableStateOf(e.de) }
    var para by remember { mutableStateOf(e.para) }
    var valor by remember { mutableStateOf(if (e.valor > 0) Dinheiro.editavel(e.valor) else "") }
    // Só categorias com teto no mês (e as deste empréstimo, se perderam o teto).
    val opcoes = remember {
        val comTeto = m.porTipo("categoria").mapNotNull { it.meta.categoriaId }.toSet() + setOf(e.de, e.para)
        banco.categorias("gasto", true).filter { it.id in comTeto }
    }
    val centavos = Dinheiro.ler(valor)
    FolhaCampos(aoFechar, "Emprestar teto em ${MESES[e.mes.monthValue - 1].lowercase()}", "Se passar do que sobra na origem, vale só a parte que cabe.") {
        listOf("De" to de, "Para" to para).forEachIndexed { i, (rotulo, atual) ->
            Campo(rotulo) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    opcoes.forEach { c -> Chip(c.nome, cor(c.cor), atual == c.id) { if (i == 0) de = c.id else para = c.id } }
                }
            }
        }
        Campo("Valor (R$)") { Entrada(valor, { valor = it }, "0,00", DECIMAL) }
        Spacer(Modifier.height(16.dp))
        Botao("Salvar empréstimo", ativo = de != 0L && para != 0L && (centavos ?: 0) > 0) {
            if (de == para) return@Botao aviso(ctx, "De e Para precisam ser categorias diferentes.")
            try {
                banco.salvarEmprestimo(e.copy(de = de, para = para, valor = centavos!!))
                App.mudou()
                aoFechar()
            } catch (x: Exception) {
                aviso(ctx, "Não salvou: ${x.message}")
            }
        }
        if (e.id != 0L) {
            Spacer(Modifier.height(8.dp))
            Botao("Desfazer empréstimo", estilo = Estilo.Perigo) {
                banco.apagarEmprestimo(e.id)
                App.mudou()
                aoFechar()
            }
        }
    }
}

// ---------------- Caixinhas ----------------

@Composable
private fun ParteCaixinhas(banco: Banco) {
    val v = App.versao
    val r = remember(v) { resumoCaixinhas(banco) }
    var editando by remember { mutableStateOf<SaldoCaixinha?>(null) }
    var nova by remember { mutableStateOf(false) }
    Secao("Total nos cofrinhos", "Saldo inicial mais depósitos, menos resgates, até ${MESES[r.ate.monthValue - 1].lowercase()}.") {
        Text(Dinheiro.txt(contando(r.total)), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = CorInvestimento)
    }
    r.ativas.forEach { s -> CartaoCaixinha(s) { editando = s } }
    Botao("+ Novo cofrinho", Modifier.padding(top = 2.dp)) { nova = true }
    val encerradas = r.lista.filter { !it.x.ativa }
    if (encerradas.isNotEmpty()) {
        TituloGrupo("Encerrados")
        CartaoLista(encerradas, { editando = it }) { s ->
            Row(Modifier.padding(vertical = 12.dp)) {
                Text(s.x.nome, Modifier.weight(1f), fontSize = 15.sp, color = Suave)
                Text(Dinheiro.txt(s.atual), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
    Enquanto(nova) { EditorCaixinha(banco, Caixinha(nome = ""), r) { nova = false } }
    Enquanto(editando) { EditorCaixinha(banco, it.x, r) { editando = null } }
}

@Composable
private fun CartaoCaixinha(s: SaldoCaixinha, aoTocar: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(Cartao).clickable(onClick = aoTocar)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🐷 " + s.x.nome, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(Dinheiro.txt(s.atual), fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
            }
            Text("Editar", color = DestaqueTexto, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        AlvoDaCaixinha(s)
    }
}

/** Barra do alvo, quanto depositar por mês e a previsão. */
@Composable
fun AlvoDaCaixinha(s: SaldoCaixinha) {
    val alvo = s.alvo
    if (alvo == null || alvo <= 0) {
        Nota(
            if (s.x.reserva) "O alvo aparece quando houver um mês encerrado com gastos ou um teto do mês." else "Sem alvo",
            Modifier.padding(top = 6.dp)
        )
        return
    }
    val fracao = maxOf(0L, s.atual).toDouble() / alvo
    Spacer(Modifier.height(8.dp))
    BarraMeta(fracao, CorInvestimento, "alvo ${s.x.id}")
    Spacer(Modifier.height(4.dp))
    Text("${pct(fracao)} de ${Dinheiro.txt(alvo)}", fontSize = 13.sp)
    s.textoDoAlvo()?.let { Text(it, fontSize = 13.sp, color = if (s.atingiu) VerdeBom else Suave) }
}

@Composable
private fun EditorCaixinha(banco: Banco, x: Caixinha, r: ResumoCaixinhas, aoFechar: () -> Unit) {
    val ctx = LocalContext.current
    val nova = x.id == 0L
    val usos = remember { if (nova) 0 else banco.usos("caixinhas", x.id) }
    var nome by remember { mutableStateOf(x.nome) }
    var alvo by remember { mutableStateOf(x.alvo?.let(Dinheiro::editavel) ?: "") }
    var prazo by remember { mutableStateOf(x.prazo) }
    var inicial by remember { mutableStateOf(if (x.saldoInicial == 0L) "" else Dinheiro.editavel(x.saldoInicial)) }
    var real by remember { mutableStateOf(x.saldoReal?.let(Dinheiro::editavel) ?: "") }
    var meses by remember { mutableStateOf(x.mesesReserva) }
    var ativa by remember { mutableStateOf(x.ativa) }
    var escolherPrazo by remember { mutableStateOf(false) }
    var confirmar by remember { mutableStateOf(false) }

    if (escolherPrazo) {
        FolhaPrazo(prazo, { escolherPrazo = false }) {
            prazo = it
            escolherPrazo = false
        }
        return
    }
    val sub = when {
        nova -> null
        usos > 0 -> "Usado em $usos ${if (usos == 1) "lançamento" else "lançamentos"}."
        else -> "Ainda não tem lançamentos."
    }
    FolhaCampos(aoFechar, if (nova) "Novo cofrinho" else "Editar cofrinho", sub) {
        Campo("Nome") { Entrada(nome, { nome = it }, teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)) }
        if (x.reserva) Campo("Alvo automático") {
            Seletor(listOf("6" to "6 meses", "12" to "12 meses"), meses.toString(), { Destaque }) { meses = it.toInt() }
            Text(
                if (r.gastoMedio == null) "O alvo aparece quando houver um mês encerrado com gastos ou um teto do mês."
                else "Alvo: ${Dinheiro.txt(r.gastoMedio * meses)}. Base: ${r.baseDoAlvo}.",
                fontSize = 13.sp, color = Suave, modifier = Modifier.padding(top = 8.dp)
            )
        } else Campo("Alvo (R$)") { Entrada(alvo, { alvo = it }, "opcional", DECIMAL) }
        Campo("Prazo") {
            if (prazo == null) Escolha("opcional", vazio = true) { escolherPrazo = true }
            else ComLimpar({ prazo = null }) { Escolha(nomeMes(prazo!!)) { escolherPrazo = true } }
        }
        Campo("Saldo em 01/01/$PRIMEIRO_ANO (R$)") { Entrada(inicial, { inicial = it }, "0,00", DECIMAL) }
        Campo("Saldo real hoje (R$)") { Entrada(real, { real = it }, "opcional", DECIMAL) }
        Text(
            "Use o saldo real para incluir o rendimento. " +
                if (x.realEm != null) "O último foi informado em ${x.realEm.format(FmtData)}; os lançamentos com data depois dela somam nele."
                else "Os lançamentos com data depois de hoje somam nele.",
            fontSize = 13.sp, color = Suave, modifier = Modifier.padding(top = 6.dp)
        )
        if (!nova && !x.reserva) {
            Spacer(Modifier.height(12.dp))
            Seletor(listOf("ativa" to "Ativo", "encerrada" to "Encerrado"), if (ativa) "ativa" else "encerrada", { Destaque }) { ativa = it == "ativa" }
        }
        Spacer(Modifier.height(16.dp))
        fun invalido(t: String) = t.isNotBlank() && Dinheiro.ler(t) == null
        Botao("Salvar cofrinho", ativo = nome.isNotBlank() && !invalido(alvo) && !invalido(inicial) && !invalido(real)) {
            if (banco.caixinhas(true).any { it.id != x.id && it.nome.equals(nome.trim(), true) }) {
                return@Botao aviso(ctx, "Já existe um cofrinho com esse nome (talvez encerrado).")
            }
            val novoReal = Dinheiro.ler(real)
            try {
                banco.salvarCaixinha(
                    x.copy(
                        nome = nome.trim(), alvo = Dinheiro.ler(alvo)?.takeIf { it > 0 }, prazo = prazo, saldoInicial = Dinheiro.ler(inicial) ?: 0,
                        saldoReal = novoReal,
                        // A data só muda quando o valor muda.
                        realEm = if (novoReal == null) null else if (novoReal == x.saldoReal) x.realEm else hoje(),
                        mesesReserva = meses, ativa = ativa
                    )
                )
                App.mudou()
                aoFechar()
                aviso(ctx, "Cofrinho salvo")
            } catch (e: Exception) {
                aviso(ctx, "Não salvou: ${e.message}")
            }
        }
        if (!nova && !x.reserva && usos == 0) {
            Spacer(Modifier.height(8.dp))
            Botao(if (confirmar) "Toque de novo para apagar" else "Apagar", estilo = Estilo.Perigo) {
                if (!confirmar) confirmar = true else {
                    banco.apagarCadastro("caixinhas", x.id)
                    App.mudou()
                    aoFechar()
                }
            }
        }
    }
}

/** Mês e ano do prazo, que pode passar de 2027. */
@Composable
private fun FolhaPrazo(atual: YearMonth?, aoFechar: () -> Unit, aoEscolher: (YearMonth) -> Unit) {
    var ano by remember { mutableStateOf(atual?.year ?: mesPadrao().year) }
    Folha(aoFechar, "Prazo") {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Botao("‹", Modifier.width(56.dp), Estilo.Claro, ativo = ano > PRIMEIRO_ANO) { ano-- }
            Text("$ano", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Botao("›", Modifier.width(56.dp), Estilo.Claro, ativo = ano < mesPadrao().year + 40) { ano++ }
        }
        Spacer(Modifier.height(10.dp))
        for (m in 1..12) YearMonth.of(ano, m).let { ym -> Opcao(MESES[m - 1], ym == atual) { aoEscolher(ym) } }
    }
}

/** Folha com campos para preencher, com a margem dos formulários e Cancelar no fim. */
@Composable
private fun FolhaCampos(aoFechar: () -> Unit, titulo: String, sub: String?, conteudo: @Composable ColumnScope.() -> Unit) = Folha(aoFechar, titulo, sub) {
    Column(Modifier.padding(horizontal = 18.dp)) {
        conteudo()
        Spacer(Modifier.height(8.dp))
        Botao("Cancelar", estilo = Estilo.Claro, aoTocar = aoFechar)
    }
}

/** Quanto havia na conta em 01/01: o saldo de janeiro começa daí. */
@Composable
fun FolhaSaldoDaConta(banco: Banco, ano: Int, aoFechar: () -> Unit) {
    val ctx = LocalContext.current
    var texto by remember { mutableStateOf(banco.saldoDaConta(ano)?.let(Dinheiro::editavel) ?: "") }
    FolhaCampos(
        aoFechar, "Saldo em 01/01/$ano",
        explicaSaldoInicial(ano, "os cofrinhos")
    ) {
        Campo("Saldo da conta (R$)") { Entrada(texto, { texto = it }, "0,00", DECIMAL) }
        Spacer(Modifier.height(16.dp))
        Botao("Salvar saldo", ativo = texto.isBlank() || Dinheiro.ler(texto) != null) {
            try {
                banco.salvarSaldoDaConta(ano, Dinheiro.ler(texto))
                App.mudou()
                aoFechar()
                aviso(ctx, "Saldo salvo")
            } catch (e: Exception) {
                aviso(ctx, "Não salvou: ${e.message}")
            }
        }
    }
}

/** Uma escolha opcional já feita, com × para tirar. */
@Composable
private fun ComLimpar(aoLimpar: () -> Unit, escolha: @Composable () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.weight(1f)) { escolha() }
    Text("×", fontSize = 22.sp, color = Suave, modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = aoLimpar).padding(horizontal = 12.dp))
}
