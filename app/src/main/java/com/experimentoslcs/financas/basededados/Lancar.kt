@file:OptIn(ExperimentalLayoutApi::class)

package com.experimentoslcs.financas.basededados

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.animateFloatAsState
import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun TelaLancar(editar: Lanc?, aoTerminar: () -> Unit) {
    val ctx = LocalContext.current
    val banco = App.banco ?: return
    val v = App.versao
    // Editando um lançamento de categoria, subcategoria ou forma já oculta, ela continua na lista.
    val catsGasto = remember(v) { banco.categorias("gasto", true) }
    val catsGanho = remember(v, editar) { banco.categorias("ganho", true).filter { it.ativa || it.id == editar?.categoriaId } }
    val subs = remember(v, editar) { banco.subcategorias(true).filter { it.ativa || it.id == editar?.subId } }
    val formas = remember(v, editar) { banco.itens("formas", true).filter { it.ativa || it.id == editar?.formaId } }

    var tipo by remember(editar) { mutableStateOf(editar?.tipo ?: "gasto") }
    var descricao by remember(editar) { mutableStateOf(editar?.descricao ?: "") }
    var valorTxt by remember(editar) { mutableStateOf(editar?.let { Dinheiro.editavel(it.valor) } ?: "") }
    var data by remember(editar) { mutableStateOf(editar?.data ?: dataSugerida()) }
    var subId by remember(editar) { mutableStateOf(editar?.subId) }
    var catGanho by remember(editar) { mutableStateOf(if (editar?.tipo == "ganho") editar.categoriaId else null) }
    var formaId by remember(editar) { mutableStateOf(editar?.formaId) }
    var parcela by remember(editar) { mutableStateOf(editar?.parcela?.toString() ?: "") }
    var de by remember(editar) { mutableStateOf(editar?.de?.toString() ?: "") }
    var obs by remember(editar) { mutableStateOf(editar?.obs ?: "") }
    var assinatura by remember(editar) { mutableStateOf(editar?.assinatura ?: false) }
    var fixo by remember(editar) { mutableStateOf(editar?.fixo ?: false) }
    var superfluo by remember(editar) { mutableStateOf(editar?.superfluo ?: false) }
    // O mês em que conta segue a data, até ser escolhido à mão.
    var mesEscolhido by remember(editar) { mutableStateOf(editar?.mes?.takeIf { it != YearMonth.from(editar.data) }) }
    var movimento by remember(editar) { mutableStateOf(editar?.movimento ?: "deposito") }
    val caixinhas = remember(v) { banco.caixinhas().map { it.id to it.nome } }
    // Editando um lançamento de caixinha já encerrada, ela continua na lista.
    val encerrada = remember(v, editar) { editar?.caixinhaId?.let { id -> banco.caixinhas(true).firstOrNull { it.id == id && !it.ativa } } }
    val opcoesCaixinha = if (encerrada == null) caixinhas else caixinhas + (encerrada.id to encerrada.nome)
    var caixinhaId by remember(editar) { mutableStateOf(editar?.caixinhaId ?: caixinhas.singleOrNull()?.first) }
    var escolherCaixinha by remember { mutableStateOf(false) }
    var escolherMes by remember { mutableStateOf(false) }
    var repetido by remember { mutableStateOf(false) }
    var salvo by remember { mutableStateOf<Salvo?>(null) }
    val mes = mesEscolhido ?: YearMonth.from(data)
    var escolherSub by remember { mutableStateOf(false) }
    var confirmarApagar by remember { mutableStateOf(false) }

    val valor = Dinheiro.ler(valorTxt)
    val pronto = descricao.isNotBlank() && valor != null && valor > 0 &&
        when (tipo) {
            "gasto" -> subs.any { it.id == subId } && formaId != null
            "ganho" -> catsGanho.any { it.id == catGanho }
            else -> opcoesCaixinha.any { it.first == caixinhaId }
        }

    fun salvar(mesmoRepetido: Boolean = false) {
        if (valor == null || valor <= 0) return aviso(ctx, "Digite um valor maior que zero.")
        if (descricao.isBlank()) return aviso(ctx, "Digite o nome.")
        listOf(data.year, mes.year).firstOrNull { it !in anosParaLancar(editar) }?.let { return aviso(ctx, textoAnoEscondido(it)) }
        val p = parcela.toIntOrNull()
        val d = de.toIntOrNull()
        if (tipo == "gasto") {
            if (subs.none { it.id == subId }) return aviso(ctx, "Escolha a subcategoria.")
            if (formaId == null) return aviso(ctx, "Escolha a forma de pagamento.")
            if ((p == null) != (d == null)) return aviso(ctx, "Preencha Parcela e De juntos (ou deixe os dois vazios).")
            if (p != null && d != null && (p < 1 || p > d)) return aviso(ctx, "A parcela precisa ficar entre 1 e o total.")
        } else if (tipo == "ganho") {
            if (catsGanho.none { it.id == catGanho }) return aviso(ctx, "Escolha a categoria do ganho.")
        } else if (opcoesCaixinha.none { it.first == caixinhaId }) return aviso(ctx, "Escolha o cofrinho.")
        if (editar == null && !mesmoRepetido && banco.repetido(tipo, valor, data)) {
            repetido = true
            return
        }
        val l = Lanc(
            id = editar?.id ?: 0,
            tipo = tipo,
            data = data,
            descricao = descricao.trim(),
            valor = valor,
            categoriaId = when (tipo) {
                "gasto" -> subs.first { it.id == subId }.categoriaId
                "ganho" -> catGanho
                else -> null
            },
            subId = if (tipo == "gasto") subId else null,
            formaId = if (tipo == "gasto") formaId else null,
            parcela = if (tipo == "gasto") p else null,
            de = if (tipo == "gasto") d else null,
            obs = if (tipo != "gasto") obs.trim().ifEmpty { null } else editar?.obs,
            assinatura = tipo == "gasto" && assinatura,
            fixo = tipo == "gasto" && fixo,
            superfluo = tipo == "gasto" && superfluo,
            mes = mes,
            movimento = if (tipo == "investimento") movimento else null,
            caixinhaId = if (tipo == "investimento") caixinhaId else null
        )
        try {
            banco.salvar(l)
        } catch (e: Exception) {
            return aviso(ctx, "Não salvou: ${e.message}")
        }
        App.mudou()
        // Gasto novo com teto na categoria ou no mês: uma folha mostra quanto falta.
        val tetos = if (editar == null && tipo == "gasto") tetosDepoisDeSalvar(banco, l) else null
        if (tetos != null) salvo = tetos else aviso(ctx, "${nomeTipo(tipo)} salvo" + if (editar == null) "" else " (alterado)")
        if (editar != null) aoTerminar() else {
            descricao = ""; valorTxt = ""; parcela = ""; de = ""; obs = ""; subId = null
            assinatura = false; fixo = false; superfluo = false; mesEscolhido = null
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp)
        ) {
            if (editar == null) {
                Seletor(listOf("gasto" to "💸 Gasto", "ganho" to "💰 Ganho", "investimento" to "🐷 Investimento"), tipo, ::corTipo) { tipo = it }
                Spacer(Modifier.height(14.dp))
            }
            AvisoBackup()
            CartaoFaixa(corTipo(tipo)) {
                Campo("Nome") {
                    Entrada(descricao, { descricao = it }, teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                }
                Campo("Valor") {
                    Entrada(valorTxt, { valorTxt = it }, "R$ 0,00", KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                Row {
                    Campo("Data", Modifier.weight(1f), ultimo = true) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val dlg = DatePickerDialog(ctx, { _, a, m, dia -> data = LocalDate.of(a, m + 1, dia) }, data.year, data.monthValue - 1, data.dayOfMonth)
                                    // Só dias dos anos que já aceitam lançamentos.
                                    val anos = anosParaLancar(editar)
                                    dlg.datePicker.minDate = java.util.GregorianCalendar(anos.first, 0, 1).timeInMillis
                                    dlg.datePicker.maxDate = java.util.GregorianCalendar(anos.last, 11, 31, 23, 59).timeInMillis
                                    dlg.show()
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(data.format(FmtData), Modifier.weight(1f), fontSize = 17.sp)
                            Text("📅", fontSize = 16.sp)
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Campo(if (mesEscolhido == null) "Conta no mês" else "Conta em outro mês", Modifier.weight(1f), ultimo = true) {
                        Escolha(nomeMes(mes)) { escolherMes = true }
                    }
                }
                HorizontalDivider(color = Linha, thickness = 1.dp)
                Column(Modifier.deslizando(TIPOS.indexOf(tipo))) {
                    if (tipo == "gasto") {
                        Campo("Forma de pagamento") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                formas.forEach { f -> Chip(f.nome, cor(f.cor), formaId == f.id) { formaId = f.id } }
                            }
                        }
                        Campo("Subcategoria") {
                            val s = subs.firstOrNull { it.id == subId }
                            val c = catsGasto.firstOrNull { it.id == s?.categoriaId }
                            Escolha(s?.nome ?: "Escolher", vazio = s == null) { escolherSub = true }
                            if (c != null) {
                                Spacer(Modifier.height(6.dp))
                                Selo(c.nome, cor(c.cor))
                            }
                        }
                        Row {
                            Campo("Parcela", Modifier.weight(1f), ultimo = true) {
                                Entrada(parcela, { parcela = it.filter(Char::isDigit).take(2) }, "—", KeyboardOptions(keyboardType = KeyboardType.Number))
                            }
                            Spacer(Modifier.width(16.dp))
                            Campo("De", Modifier.weight(1f), ultimo = true) {
                                Entrada(de, { de = it.filter(Char::isDigit).take(2) }, "—", KeyboardOptions(keyboardType = KeyboardType.Number))
                            }
                        }
                        HorizontalDivider(color = Linha, thickness = 1.dp)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Marca("Assinatura", assinatura, Modifier.weight(1f)) { assinatura = it }
                            Marca("Fixo", fixo, Modifier.weight(1f)) { fixo = it }
                            Marca("Supérfluo", superfluo, Modifier.weight(1f)) { superfluo = it }
                        }
                    } else if (tipo == "investimento") {
                        Campo("Movimento") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("deposito", "resgate").forEach { m -> Chip(nomeMovimento(m), CorInvestimento, movimento == m) { movimento = m } }
                            }
                        }
                        Campo("Cofrinho") {
                            val nome = opcoesCaixinha.firstOrNull { it.first == caixinhaId }?.second
                            Escolha(nome ?: "Escolher", vazio = nome == null) { escolherCaixinha = true }
                        }
                        Campo("Observação", ultimo = true) {
                            Entrada(obs, { obs = it }, teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                        }
                    } else {
                        Campo("Categoria") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                catsGanho.forEach { c -> Chip(c.nome, cor(c.cor), catGanho == c.id) { catGanho = c.id } }
                            }
                        }
                        Campo("Observação", ultimo = true) {
                            Entrada(obs, { obs = it }, teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                        }
                    }
                }
            }
            if (editar != null) {
                Spacer(Modifier.height(14.dp))
                Botao("Apagar lançamento", estilo = Estilo.Perigo) { confirmarApagar = true }
                Spacer(Modifier.height(8.dp))
                Botao("Cancelar", estilo = Estilo.Claro) { aoTerminar() }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .background(Fundo)
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 18.dp)
        ) {
            Botao(
                if (editar == null) "Salvar ${nomeTipo(tipo).lowercase()}" else "Salvar alterações",
                ativo = pronto
            ) { salvar() }
        }
    }

    Enquanto(escolherMes) { FolhaMes(mes, anosParaLancar(editar), { escolherMes = false }) { mesEscolhido = it.takeIf { m -> m != YearMonth.from(data) } } }

    Enquanto(escolherCaixinha) { Folha({ escolherCaixinha = false }, "Cofrinho", "Para criar outro, abra a aba Metas › Cofrinhos.") {
        opcoesCaixinha.forEach { (id, nome) ->
            Opcao(nome, id == caixinhaId) {
                caixinhaId = id
                escolherCaixinha = false
            }
        }
    } }

    Enquanto(repetido) { Folha(
        { repetido = false }, "Parece repetido",
        "Já existe um ${nomeTipo(tipo).lowercase()} de ${Dinheiro.txt(valor ?: 0)} em ${data.format(FmtData)}. Salvar mesmo assim?"
    ) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp)) {
            Botao("Salvar mesmo assim") {
                repetido = false
                salvar(mesmoRepetido = true)
            }
            Spacer(Modifier.height(8.dp))
            Botao("Cancelar", estilo = Estilo.Claro) { repetido = false }
        }
    } }

    Enquanto(salvo) { s ->
        Folha({ salvo = null }, "Gasto salvo", "${s.nome} · ${Dinheiro.txt(s.valor)} · ${nomeMes(s.mes)}") {
            Column(Modifier.padding(horizontal = 18.dp)) {
                // Cada gasto salvo abre uma folha nova, com as barras dela.
                Lugar("salvo/${remember { System.nanoTime() }}") { s.linhas.forEach { ConteudoMeta(it) } }
                Spacer(Modifier.height(12.dp))
                Botao("Novo lançamento") { salvo = null }
            }
        }
    }

    Enquanto(escolherSub) { FolhaSubcategoria(banco, subId, { escolherSub = false }, editar?.subId) {
        subId = it
        escolherSub = false
    } }

    if (editar != null) Enquanto(confirmarApagar) {
        Folha({ confirmarApagar = false }, "Apagar lançamento?", "\"${editar.descricao}\" de ${Dinheiro.txt(editar.valor)} será apagado do banco.") {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp)) {
                Botao("Apagar", cor = Vermelho) {
                    banco.apagar(editar.id)
                    App.mudou()
                    confirmarApagar = false
                    aviso(ctx, "Lançamento apagado")
                    aoTerminar()
                }
                Spacer(Modifier.height(8.dp))
                Botao("Cancelar", estilo = Estilo.Claro) { confirmarApagar = false }
            }
        }
    }
}

/** As subcategorias, separadas por categoria. A [oculta] do lançamento em edição também aparece. */
@Composable
fun FolhaSubcategoria(banco: Banco, sel: Long?, aoFechar: () -> Unit, oculta: Long? = null, aoEscolher: (Long) -> Unit) {
    val v = App.versao
    val cats = remember(v) { banco.categorias("gasto", true) }
    val subs = remember(v) {
        val ativas = cats.filter { it.ativa }.map { it.id }.toSet()
        banco.subcategorias(true).filter { (it.ativa && it.categoriaId in ativas) || it.id == oculta }
    }
    Folha(aoFechar, "Subcategoria") {
        cats.forEach { c ->
            val daCat = subs.filter { it.categoriaId == c.id }
            if (daCat.isNotEmpty()) {
                GrupoOpcoes(c.nome, cor(c.cor))
                daCat.forEach { s -> Opcao(s.nome, s.id == sel) { aoEscolher(s.id) } }
            }
        }
    }
}

/** O que a folha mostra depois de salvar um gasto. */
private class Salvo(val nome: String, val valor: Long, val mes: YearMonth, val linhas: List<LinhaMeta>)

private fun tetosDepoisDeSalvar(banco: Banco, l: Lanc): Salvo? {
    val m = metasDoMes(banco, l.mes)
    val linhas = m.porTipo("categoria").filter { it.meta.categoriaId == l.categoriaId && it.alvo != null } + listOfNotNull(m.linhaDoMes())
    return if (linhas.isEmpty()) null else Salvo(l.descricao, l.valor, l.mes, linhas)
}

/** Caixa de marcar com rótulo (Assinatura, Fixo, Supérfluo), desenhada pelo app. */
@Composable
private fun Marca(rotulo: String, marcada: Boolean, modifier: Modifier, aoMudar: (Boolean) -> Unit) {
    val forca by animateFloatAsState(if (marcada) 1f else 0f, Ritmo.cor(), label = "caixa de marcar")
    Row(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { aoMudar(!marcada) }
            .padding(vertical = 10.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(lerp(Cartao, Destaque, forca))
                .border(2.dp, lerp(Suave, Destaque, forca), RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (forca > 0f) Text(
                "✓", color = SobreDestaque, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer {
                    scaleX = forca
                    scaleY = forca
                }
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(rotulo, color = Texto, fontSize = 15.sp, maxLines = 1)
    }
}
