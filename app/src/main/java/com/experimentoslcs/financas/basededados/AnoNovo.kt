package com.experimentoslcs.financas.basededados

import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.YearMonth

/** O mesmo nos temas claro e escuro, para o texto branco continuar legível. */
private val VermelhoAviso = Color(0xFFD0342A)

/** Página rolável com o botão de ano fixo no topo: trocar o ano mantém o mês. Com um ano só, não há botão. */
@Composable
fun PaginaComAno(mes: YearMonth, aoMudarMes: (YearMonth) -> Unit, mostrarAno: Boolean = true, conteudo: @Composable ColumnScope.() -> Unit) {
    val anos = anosDoApp()
    val comBotao = mostrarAno && anos.first < anos.last
    Column(Modifier.fillMaxSize()) {
        if (comBotao) Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            EscolhaAno(mes.year, anos) { aoMudarMes(mes.withYear(it)) }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = if (comBotao) 10.dp else 14.dp, bottom = 40.dp),
            content = conteudo
        )
    }
}

/** 2027 | 2028. Com muitos anos, só os cinco em volta do escolhido; tocar no da ponta mostra os seguintes. */
@Composable
fun EscolhaAno(ano: Int, anos: IntRange, aoEscolher: (Int) -> Unit) {
    val primeiro = (ano - 2).coerceIn(anos.first, maxOf(anos.first, anos.last - 4))
    val lista = (primeiro..minOf(anos.last, primeiro + 4)).toList()
    Seletor(lista.map { "$it" to "$it" }, "$ano", { Destaque }) { aoEscolher(it.toInt()) }
}

/** Aviso de um ano novo, que abre e fecha: o que configurar e o que vale saber. Fechado, fica vermelho. Some ao ser dispensado, depois que o ano começa. */
@Composable
fun AvisoDoAno(banco: Banco, ano: Int) {
    val ctx = LocalContext.current
    val v = App.versao
    val momento = Anos.momento(ano) ?: return
    val aberto = Anos.aberto(ano)
    var editarSaldo by remember { mutableStateOf(false) }
    val fundo by animateColorAsState(if (aberto) Cartao else VermelhoAviso, Ritmo.lugar(), label = "aviso do ano")
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(14.dp)).background(fundo)) {
        Row(
            Modifier.fillMaxWidth().clickable { Anos.abrir(ctx, ano, !aberto) }.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📅 " + tituloDoAviso(ano, momento), Modifier.weight(1f), fontFamily = Montserrat, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (aberto) DestaqueTexto else Color.White)
            Setinha(aberto, if (aberto) DestaqueTexto else Color.White)
        }
        AnimatedVisibility(aberto, enter = expandVertically(Ritmo.lugar()) + fadeIn(Ritmo.lugar()), exit = shrinkVertically(Ritmo.lugar()) + fadeOut(Ritmo.cor())) { Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
            Text(aberturaDoAviso(ano, momento), fontSize = 14.sp)

            Parte("Para configurar")
            Item("Saldo em 01/01/$ano", "Confira se bate com o banco e corrija, se for preciso. Agora: ${remember(v, ano) { textoDoSaldoInicial(banco, ano) }}.")
            Botao("Corrigir saldo", estilo = Estilo.Claro) { editarSaldo = true }
            Spacer(Modifier.height(14.dp))
            Item("Metas e tetos", remember(v, ano, Anos.zerado(ano)) { textoDasMetas(banco, ano) })
            BotoesDasMetas(banco, ano)

            Parte("Bom ter em mente")
            bomTerEmMente(ano).forEach { Row(Modifier.padding(vertical = 3.dp)) { Text("•  ", fontSize = 13.sp, color = Suave); Text(it, fontSize = 13.sp) } }

            if (momento == Momento.Comecou) {
                Spacer(Modifier.height(12.dp))
                Botao("Entendi, não mostrar mais", estilo = Estilo.Claro) { Anos.dispensar(ctx, ano) }
            }
        } }
    }
    Enquanto(editarSaldo) { FolhaSaldoDaConta(banco, ano) { editarSaldo = false } }
}

@Composable
private fun Parte(texto: String) {
    HorizontalDivider(Modifier.padding(top = 14.dp, bottom = 10.dp), color = Linha, thickness = 1.dp)
    Text(texto, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Suave, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
private fun Item(titulo: String, texto: String) {
    Text(titulo, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    Text(texto, fontSize = 13.sp, color = Suave, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
}

/** "Usar as mesmas" e "Começar do zero"; depois de zerar, só o primeiro. */
@Composable
private fun BotoesDasMetas(banco: Banco, ano: Int) {
    val ctx = LocalContext.current
    val v = App.versao
    if (!remember(v, ano) { podeCopiarMetas(banco, ano) }) return
    Botao("Usar as mesmas de ${ano - 1}") { usarAsMesmasMetas(ctx, banco, ano) }
    if (!Anos.zerado(ano)) {
        Spacer(Modifier.height(8.dp))
        Botao("Começar do zero", estilo = Estilo.Claro) { comecarMetasDoZero(ctx, ano) }
    }
}

/** Na aba Metas, com o aviso fechado ou dispensado: a cópia continua à mão enquanto o ano não tem metas. */
@Composable
fun MetasDoAnoNovo(banco: Banco, ano: Int) {
    val ctx = LocalContext.current
    val v = App.versao
    if (Anos.aberto(ano) || !remember(v, ano) { podeCopiarMetas(banco, ano) }) return
    Botao("Usar as mesmas de ${ano - 1}", estilo = Estilo.Claro) { usarAsMesmasMetas(ctx, banco, ano) }
    Spacer(Modifier.height(8.dp))
}

/** O mês em que o [ano] passa a aparecer no app. */
@Composable
fun FolhaLiberacao(ano: Int, aoFechar: () -> Unit) {
    val ctx = LocalContext.current
    Folha(aoFechar, "Liberar a configuração de $ano", "A partir do mês escolhido, $ano aparece no app, para configurar e lançar.") {
        for (m in 1..12) YearMonth.of(ano - 1, m).let { ym ->
            Opcao(nomeMes(ym), ym == Anos.liberacao(ano)) { Anos.mudarLiberacao(ctx, ano, ym); aoFechar() }
        }
    }
}
