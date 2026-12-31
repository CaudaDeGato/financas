@file:OptIn(ExperimentalLayoutApi::class)

package com.experimentoslcs.financas.basededados

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId

private val FmtQuando = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm")

private fun quando(b: ItemBackup): String = b.quando.format(FmtQuando)

private fun detalheBackup(b: ItemBackup): String = listOfNotNull(
    "Automático".takeIf { b.automatico },
    "Cópia antes de restaurar".takeIf { b.antesDeRestaurar },
    "Cópia antes do reset".takeIf { b.antesDoReset },
    b.lancamentos?.let { "$it ${if (it == 1) "lançamento" else "lançamentos"}" },
    tamanho(b.bytes)
).joinToString(" · ")

private fun tamanho(bytes: Long): String =
    if (bytes < 1024 * 1024) String.format(LOCAL, "%.0f KB", bytes / 1024.0) else String.format(LOCAL, "%.1f MB", bytes / 1048576.0)

fun tituloCadastro(chave: String): String = when (chave) {
    "catGasto" -> "Categorias de gasto"
    "catGanho" -> "Categorias de ganho"
    else -> "Formas de pagamento"
}

@Composable
private fun Nota(texto: String) {
    Text(texto, fontSize = 13.sp, color = Suave)
}

/** Interruptor na cor de destaque; desligado, cinza. */
@Composable
private fun Interruptor(ligado: Boolean, aoMudar: (Boolean) -> Unit) = Switch(
    checked = ligado, onCheckedChange = aoMudar,
    colors = SwitchDefaults.colors(
        checkedTrackColor = Destaque, uncheckedThumbColor = Suave, uncheckedTrackColor = Leve, uncheckedBorderColor = Suave
    )
)

@Composable
fun TelaAjustes(abrirCadastro: (String) -> Unit) {
    val ctx = LocalContext.current
    val banco = App.banco ?: return
    val v = App.versao
    var arquivoRestaurar by remember { mutableStateOf<Uri?>(null) }
    val trocarCores = LocalTrocaSuave.current
    var pastaTrocada by remember { mutableIntStateOf(0) }
    // A pasta é lida depois que a tela já abriu; até lá, valem os backups lidos da última vez.
    LaunchedEffect(v, pastaTrocada) { Backup.atualizar(ctx) }
    var lembrete by remember { mutableStateOf(App.prefs(ctx).getBoolean("lembrete", true)) }

    var aberto by remember { mutableStateOf<ItemBackup?>(null) }
    var excluir by remember { mutableStateOf<ItemBackup?>(null) }
    var etiquetando by remember { mutableStateOf<ItemBackup?>(null) }
    var reset by remember { mutableStateOf(false) }
    var editarSaldo by remember { mutableStateOf<Int?>(null) }
    var mudarLiberacao by remember { mutableStateOf(false) }
    val trocar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                aviso(ctx, App.escolherPasta(ctx, uri))
                Backup.esquecer()
                pastaTrocada++
            } catch (e: Exception) {
                aviso(ctx, "Não deu certo: ${e.message}")
            }
        }
    }
    val trocarBackups = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                aviso(ctx, Backup.escolherPasta(ctx, uri))
            } catch (e: Exception) {
                aviso(ctx, "Não deu certo: ${e.message}")
            }
            pastaTrocada++
        }
    }
    val escolherBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) arquivoRestaurar = uri
    }

    val rolagem = rememberScrollState()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rolagem)
            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 40.dp)
    ) {
        TituloGrupo("Tema")
        Seletor(
            listOf("claro" to "☀️ Claro", "escuro" to "🌙 Escuro", "amoled" to "⚫ AMOLED"),
            if (App.amoled) "amoled" else if (App.escuro) "escuro" else "claro", { Destaque }
        ) { t -> trocarCores { App.trocarTema(ctx, t) } }
        Spacer(Modifier.height(4.dp))

        TituloGrupo("Cor de destaque")
        CartaoCfg {
            DESTAQUES.chunked(5).forEach { linha ->
                Row(Modifier.fillMaxWidth()) {
                    linha.forEach { c ->
                        val sel = c.nome == App.destaque.nome
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { trocarCores { App.trocarDestaque(ctx, c) } }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(c.base)
                                    .border(if (sel) 3.dp else 0.dp, if (sel) Texto else Color.Transparent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (sel) Text("✓", color = c.sobre, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                c.nome, fontSize = 11.sp, color = if (sel) Texto else Suave, maxLines = 1,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        TituloGrupo("Animações")
        CartaoCfg {
            Row(Modifier.fillMaxWidth().clickable { App.trocarAnimar(ctx, !App.animar) }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Animações do app", fontSize = 15.sp)
                    Text("Desligadas, tudo muda na hora", fontSize = 12.sp, color = Suave)
                }
                Interruptor(App.animar) { App.trocarAnimar(ctx, it) }
            }
        }

        TituloGrupo("Cadastros")
        listOf("catGasto", "catGanho", "formas").forEach { chave ->
            Botao(tituloCadastro(chave), Modifier.padding(bottom = 8.dp), Estilo.Claro, aEsquerda = true) { abrirCadastro(chave) }
        }

        TituloGrupo("Conta")
        anosDoApp().forEach { ano ->
            CartaoCfg {
                Text("Saldo em 01/01/$ano", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Nota(remember(v, ano) { textoDoSaldoInicial(banco, ano) } + ".")
                Botao(if (remember(v, ano) { banco.saldoDaConta(ano) } == null) "Informar saldo" else "Mudar saldo", estilo = Estilo.Claro) { editarSaldo = ano }
            }
        }

        val novo = proximoAno()
        TituloGrupo("Próximo ano")
        CartaoCfg {
            Text("Liberar a configuração de $novo", fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Nota("Em ${nomeMesDe(Anos.liberacao(novo))}. Antes disso, $novo não aparece no app.")
            Botao("Mudar o mês", estilo = Estilo.Claro) { mudarLiberacao = true }
        }

        TituloGrupo("Indicadores")
        CartaoCfg {
            Nota("Escolha o que aparece nos Indicadores. Ocultar não muda nenhuma conta.")
            ItemIndicador.entries.forEach { item ->
                val ligado = App.mostra(item)
                Row(Modifier.fillMaxWidth().clickable { App.mostrar(ctx, item, !ligado) }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.nome, fontSize = 15.sp)
                        Text(item.onde, fontSize = 12.sp, color = Suave)
                    }
                    Interruptor(ligado) { App.mostrar(ctx, item, it) }
                }
            }
        }

        TituloGrupo("Backup")
        CartaoCfg {
            val ultimo = remember(v) { Backup.ultimo(ctx) }
            Text(
                if (ultimo == 0L) "Último backup: nunca"
                else "Último backup: " + Instant.ofEpochMilli(ultimo).atZone(ZoneId.systemDefault()).toLocalDate().format(FmtData),
                fontSize = 16.sp, fontWeight = FontWeight.Medium
            )
            Botao("Fazer backup agora") {
                try {
                    val f = Backup.fazer(ctx)
                    App.mudou()
                    aviso(ctx, "Backup salvo: ${f.name}")
                } catch (e: Exception) {
                    aviso(ctx, "Backup falhou: ${e.message}")
                }
            }
            Botao("Fazer backup e enviar para o Drive", estilo = Estilo.Claro) {
                try {
                    val f = Backup.fazer(ctx)
                    App.mudou()
                    Backup.compartilhar(ctx, f.uri, f.name)
                } catch (e: Exception) {
                    aviso(ctx, "Não deu certo: ${e.message}")
                }
            }
            Botao("Restaurar de outro arquivo", estilo = Estilo.Claro) { escolherBackup.launch(arrayOf("*/*")) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Lembrete semanal de backup", Modifier.weight(1f), fontSize = 15.sp)
                Interruptor(lembrete) {
                    lembrete = it
                    App.prefs(ctx).edit().putBoolean("lembrete", it).apply()
                }
            }
        }

        TituloGrupo("Pasta de backups")
        CartaoCfg {
            Text(remember(pastaTrocada) { App.nomePasta(ctx, Backup.arvore(ctx)) }, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Nota("Separada da pasta do app. Ao trocar, os backups já feitos continuam na pasta anterior.")
            Botao("Trocar a pasta de backups", estilo = Estilo.Claro) { trocarBackups.launch(App.inicioSeletor) }
        }

        val backups = Backup.lista
        TituloGrupo("Backups na pasta" + if (backups == null) "" else " (${backups.size})")
        CartaoCfg {
            if (backups == null) Nota("Lendo a pasta…")
            else if (backups.isEmpty()) Nota("Nenhum backup ainda.")
            else Nota("Toque num backup para restaurar, enviar ou excluir.")
            // Com a tela já rolada, a lista vem inteira, para voltar ao mesmo lugar.
            backups?.take(aosPoucos(backups.size, tudo = rolagem.value > 0))?.forEachIndexed { i, b ->
                if (i > 0) HorizontalDivider(color = Linha, thickness = 1.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { aberto = b }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(quando(b), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        if (b.etiqueta != null) Text("🏷️ " + b.etiqueta, fontSize = 13.sp, color = DestaqueTexto, fontWeight = FontWeight.Medium)
                        Text(detalheBackup(b), fontSize = 12.sp, color = Suave)
                    }
                    Text("›", fontSize = 20.sp, color = Suave)
                }
            }
        }

        TituloGrupo("Pasta do app")
        CartaoCfg {
            Text(App.nomePasta(ctx), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Nota("Nela fica o financas.db (o banco em uso). O app só acessa esta pasta e a de backups. Dá para ver e copiar tudo pelo app Arquivos.")
            Botao("Trocar de pasta", estilo = Estilo.Claro) { trocar.launch(App.inicioSeletor) }
        }
        TituloGrupo("Recomeçar do zero")
        CartaoCfg {
            Nota("Apaga todos os lançamentos, metas e cofrinhos e volta os cadastros ao início. Antes, o app guarda um backup marcado como \"Cópia antes do reset\". A pasta de backups nunca é apagada.")
            Botao("⚠️ RESET", cor = Vermelho) { reset = true }
        }
        val versaoApp = remember {
            try {
                @Suppress("DEPRECATION") ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
            } catch (e: Exception) {
                "?"
            }
        }
        Text(
            "Versão do app $versaoApp", color = Suave, fontSize = 14.sp, textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        )
    }

    Enquanto(editarSaldo) { ano -> FolhaSaldoDaConta(banco, ano) { editarSaldo = null } }
    Enquanto(mudarLiberacao) { FolhaLiberacao(proximoAno()) { mudarLiberacao = false } }

    Enquanto(aberto) { b ->
        Folha({ aberto = null }, "Backup de " + quando(b), (b.etiqueta?.let { "🏷️ $it · " } ?: "") + detalheBackup(b)) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp)) {
                Botao("Restaurar este backup") {
                    aberto = null
                    arquivoRestaurar = b.uri
                }
                Spacer(Modifier.height(8.dp))
                Botao("Enviar (Drive e outros)", estilo = Estilo.Claro) {
                    aberto = null
                    try {
                        Backup.compartilhar(ctx, b.uri, b.nome)
                    } catch (e: Exception) {
                        aviso(ctx, "Não deu certo: ${e.message}")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Botao(if (b.etiqueta == null) "Pôr etiqueta" else "Mudar etiqueta", estilo = Estilo.Claro) {
                    aberto = null
                    etiquetando = b
                }
                Spacer(Modifier.height(8.dp))
                Botao("Excluir", estilo = Estilo.Perigo) {
                    aberto = null
                    excluir = b
                }
                Spacer(Modifier.height(8.dp))
                Botao("Cancelar", estilo = Estilo.Claro) { aberto = null }
            }
        }
    }
    Enquanto(reset) {
        var confirma by remember { mutableStateOf("") }
        Folha(
            { reset = false }, "Recomeçar tudo do zero?",
            "Todos os lançamentos, metas e cofrinhos serão apagados e os cadastros voltam ao início. Antes, o app faz um backup, marcado como \"Cópia antes do reset\", na pasta de backups (que nunca é apagada). Para confirmar, escreva RESET abaixo."
        ) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp)) {
                Campo("Escreva RESET", ultimo = true) {
                    Entrada(confirma, { confirma = it.take(10) }, "RESET", KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                }
                Spacer(Modifier.height(12.dp))
                Botao("Resetar agora", cor = Vermelho, ativo = confirma.trim().uppercase() == "RESET") {
                    reset = false
                    try {
                        aviso(ctx, App.resetar(ctx))
                    } catch (e: Exception) {
                        aviso(ctx, "Reset cancelado, nada foi apagado: ${e.message}")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Botao("Cancelar", estilo = Estilo.Claro) { reset = false }
            }
        }
    }
    Enquanto(etiquetando) { et ->
        var texto by remember(et) { mutableStateOf(et.etiqueta ?: "") }
        Folha({ etiquetando = null }, "Etiqueta do backup", "Backup de " + quando(et) + ". Deixe vazio para tirar a etiqueta.") {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp)) {
                Campo("Etiqueta", ultimo = true) {
                    Entrada(texto, { texto = it.take(40) }, "Ex.: antes da limpeza de dezembro",
                        KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                }
                Spacer(Modifier.height(12.dp))
                Botao("Salvar etiqueta") {
                    etiquetando = null
                    aviso(ctx, if (Backup.etiquetar(ctx, et, texto)) "Etiqueta salva." else "Não consegui mudar o nome do arquivo.")
                    App.mudou()
                }
                Spacer(Modifier.height(8.dp))
                Botao("Cancelar", estilo = Estilo.Claro) { etiquetando = null }
            }
        }
    }
    Enquanto(excluir) { x ->
        Folha({ excluir = null }, "Excluir este backup?", "Backup de " + quando(x) + ". O arquivo é apagado da pasta Backups e não volta.") {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp)) {
                Botao("Excluir", cor = Vermelho) {
                    excluir = null
                    aviso(ctx, if (Backup.excluir(ctx, x)) "Backup excluído." else "Não consegui excluir.")
                    App.mudou()
                }
                Spacer(Modifier.height(8.dp))
                Botao("Cancelar", estilo = Estilo.Claro) { excluir = null }
            }
        }
    }

    Enquanto(arquivoRestaurar) { RestaurarBackup(it) { arquivoRestaurar = null } }
}

/** Confirma antes de trocar o banco pelo do backup; se ele for de uma versão mais nova, só avisa. */
@Composable
fun RestaurarBackup(uri: Uri, aoFechar: () -> Unit) {
    val ctx = LocalContext.current
    val maisNovo = remember(uri) { Backup.maisNovo(ctx, uri) }
    if (maisNovo) Folha(aoFechar, "Backup de uma versão mais nova", Backup.MAIS_NOVO + " Nada foi trocado.") {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp)) { Botao("Entendi", aoTocar = aoFechar) }
    } else Folha(
        aoFechar, "Restaurar este backup?",
        "Todos os dados atuais serão trocados pelos do backup escolhido. Antes, o app guarda uma cópia do banco atual na pasta de backups."
    ) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp)) {
            Botao("Restaurar", cor = Vermelho) {
                aoFechar()
                try {
                    aviso(ctx, Backup.restaurar(ctx, uri))
                } catch (e: Exception) {
                    aviso(ctx, "Não restaurou: ${e.message}")
                    if (App.banco == null) runCatching { App.carregar(ctx) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Botao("Cancelar", estilo = Estilo.Claro) { aoFechar() }
        }
    }
}

// ---------------- Cadastros ----------------

private data class Edicao(
    val tabela: String,
    val id: Long?,           // null = novo
    val nome: String,
    val cor: String?,        // null = sem cor (subcategoria)
    val ativa: Boolean,
    val categoriaId: Long? = null,
    val tipoCategoria: String? = null
)

@Composable
fun TelaCadastro(chave: String) {
    val ctx = LocalContext.current
    val banco = App.banco ?: return
    val v = App.versao
    var edicao by remember { mutableStateOf<Edicao?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 40.dp)
    ) {
        Text(
            "Toque num item para renomear, trocar a cor ou ocultar. Só dá para apagar o que nunca foi usado; " +
                "o que já foi usado pode ser ocultado (some das opções, mas fica nos lançamentos antigos).",
            fontSize = 14.sp, color = Suave, modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 10.dp)
        )
        if (chave == "catGasto") {
            val cats = remember(v) { banco.categorias("gasto", todas = true) }
            val subs = remember(v) { banco.subcategorias(todas = true) }
            cats.forEach { c ->
                CartaoCfg {
                    LinhaItem(c.nome, c.cor, c.ativa) {
                        edicao = Edicao("categorias", c.id, c.nome, c.cor, c.ativa, tipoCategoria = "gasto")
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        subs.filter { it.categoriaId == c.id }.forEach { s ->
                            Chip(if (s.ativa) s.nome else "${s.nome} (oculta)", cor(c.cor), false) {
                                edicao = Edicao("subcategorias", s.id, s.nome, null, s.ativa, categoriaId = c.id)
                            }
                        }
                        Chip("+ Nova", Destaque, false) {
                            edicao = Edicao("subcategorias", null, "", null, true, categoriaId = c.id)
                        }
                    }
                }
            }
            Botao("+ Nova categoria de gasto", Modifier.padding(top = 4.dp)) {
                edicao = Edicao("categorias", null, "", PALETA[0], true, tipoCategoria = "gasto")
            }
        } else {
            val tabela = if (chave == "catGanho") "categorias" else chave
            val tipoCat = if (chave == "catGanho") "ganho" else null
            val itens = remember(v, chave) {
                if (chave == "catGanho") banco.categorias("ganho", todas = true).map { Item(it.id, it.nome, it.cor, it.ativa) }
                else banco.itens(chave, todas = true)
            }
            CartaoFaixa(null, PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
                itens.forEachIndexed { i, item ->
                    if (i > 0) HorizontalDivider(color = Linha, thickness = 1.dp)
                    Box(Modifier.padding(vertical = 12.dp)) {
                        LinhaItem(item.nome, item.cor, item.ativa) {
                            edicao = Edicao(tabela, item.id, item.nome, item.cor, item.ativa, tipoCategoria = tipoCat)
                        }
                    }
                }
            }
            Botao(if (chave == "formas") "+ Nova forma de pagamento" else "+ Nova categoria de ganho", Modifier.padding(top = 12.dp)) {
                edicao = Edicao(tabela, null, "", PALETA[0], true, tipoCategoria = tipoCat)
            }
        }
    }

    Enquanto(edicao) { e ->
        val usos = remember(e) { if (e.id == null) 0 else banco.usos(e.tabela, e.id) }
        val ligados = remember(e) { if (e.id == null || usos > 0) null else avisoAoApagar(banco.ligadosA(e.tabela, e.id)) }
        EditorItem(e, usos, ligados, aoFechar = { edicao = null }, aoSalvar = { nome, corNova, ativa ->
            try {
                if (e.id == null) {
                    when (e.tabela) {
                        "subcategorias" -> banco.inserirSub(e.categoriaId!!, nome)
                        "categorias" -> banco.inserirCategoria(e.tipoCategoria!!, nome, corNova!!)
                        else -> banco.inserirItem(e.tabela, nome, corNova!!)
                    }
                } else {
                    banco.atualizar(e.tabela, e.id, nome, corNova, ativa)
                }
                App.mudou()
                edicao = null
            } catch (x: Exception) {
                aviso(ctx, "Não salvou: ${x.message}")
            }
        }, aoApagar = {
            try {
                banco.apagarCadastro(e.tabela, e.id!!)
                App.mudou()
                edicao = null
            } catch (x: Exception) {
                aviso(ctx, "Não apagou: ${x.message}")
            }
        })
    }
}

@Composable
private fun LinhaItem(nome: String, corHex: String, ativa: Boolean, aoTocar: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = aoTocar),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Ponto(cor(corHex).copy(alpha = if (ativa) 1f else 0.4f), 10)
        Spacer(Modifier.width(8.dp))
        Text(
            if (ativa) nome else "$nome (oculta)", Modifier.weight(1f),
            fontWeight = FontWeight.Medium, fontSize = 16.sp, color = if (ativa) Texto else Suave
        )
        Text("Editar", color = DestaqueTexto, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun EditorItem(
    e: Edicao,
    usos: Int,
    ligados: String?,
    aoFechar: () -> Unit,
    aoSalvar: (String, String?, Boolean) -> Unit,
    aoApagar: () -> Unit
) {
    var nome by remember { mutableStateOf(e.nome) }
    var corEsc by remember { mutableStateOf(e.cor) }
    var ativa by remember { mutableStateOf(e.ativa) }
    var confirmar by remember { mutableStateOf(false) }
    val sub = when {
        e.id == null -> null
        usos > 0 -> "Usado em $usos ${if (usos == 1) "lançamento" else "lançamentos"}."
        ligados != null -> "Sem lançamentos. $ligados"
        else -> "Ainda não foi usado."
    }
    Folha(aoFechar, if (e.id == null) "Novo" else "Editar", sub) {
        Column(Modifier.padding(horizontal = 18.dp)) {
            Campo("Nome", ultimo = corEsc == null && e.id == null) {
                Entrada(nome, { nome = it }, teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            }
            if (corEsc != null) {
                Campo("Cor", ultimo = e.id == null) {
                    FlowRow(
                        Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PALETA.forEach { h ->
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .background(cor(h), CircleShape)
                                    .border(3.dp, if (h.equals(corEsc, true)) Texto else Color.Transparent, CircleShape)
                                    .clickable { corEsc = h }
                            )
                        }
                    }
                }
            }
            if (e.id != null) {
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = ativa, onCheckedChange = { ativa = it }, colors = CheckboxDefaults.colors(checkedColor = Destaque))
                    Text("Aparece nas opções", fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Botao("Salvar", ativo = nome.isNotBlank()) { aoSalvar(nome.trim(), corEsc, ativa) }
            if (e.id != null && usos == 0) {
                Spacer(Modifier.height(8.dp))
                Botao(if (confirmar) "Toque de novo para apagar" else "Apagar", estilo = Estilo.Perigo) {
                    if (confirmar) aoApagar() else confirmar = true
                }
            }
            Spacer(Modifier.height(8.dp))
            Botao("Cancelar", estilo = Estilo.Claro, aoTocar = aoFechar)
        }
    }
}
