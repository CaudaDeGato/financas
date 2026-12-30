package com.experimentoslcs.financas.basededados

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/** Percorre as telas com um banco de exemplo, confere os fluxos principais e guarda uma imagem de cada tela. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w411dp-h914dp-420dpi")
class TelasTest {
    // Nos testes o WorkManager (lembrete de backup) não se inicia sozinho; precisa estar pronto antes da tela.
    @get:Rule(order = 0)
    val lembretes = object : ExternalResource() {
        override fun before() {
            // O dia fica parado, para as telas não mudarem com a data do teste.
            relogio = { LocalDate.of(2026, 12, 24) }
            if (!WorkManager.isInitialized()) WorkManager.initialize(ApplicationProvider.getApplicationContext<Context>(), Configuration.Builder().build())
        }

        override fun after() {
            relogio = LocalDate::now
        }
    }

    @get:Rule(order = 1)
    val tela = createAndroidComposeRule<MainActivity>()

    private fun foto(nome: String) {
        tela.waitForIdle()
        captureScreenRoboImage("build/telas/$nome.png")
    }

    private fun abrir(aba: String, tema: String = "claro", exemplo: Boolean = true) {
        val atv = tela.activity
        val arquivo = File(atv.filesDir, Banco.NOME_ARQUIVO)
        TelasTest::class.java.getResourceAsStream("/teste.db")!!.use { e -> arquivo.outputStream().use { e.copyTo(it) } }
        App.prefs(atv).edit().putBoolean("pediuNotificacao", true).apply()
        tela.runOnUiThread {
            App.banco = Banco(arquivo).also { if (exemplo) metasECaixinhas(it) }
            App.trocarTema(atv, tema)
            atv.setContent { Tema { TelaPrincipal(aba) } }
        }
        tela.waitForIdle()
    }

    /** Metas, empréstimo, depósitos, um resgate e um gasto pago com ele, para as telas novas. */
    private fun metasECaixinhas(b: Banco) {
        val cats = b.categorias("gasto").associate { it.nome to it.id }
        val subs = b.subcategorias().associate { it.nome to it.id }
        listOf("Alimentação" to 90000L, "Transporte" to 30000L, "Casa e contas" to 230000L, "Entretenimento" to 10000L).forEach { (n, v) ->
            b.salvarMeta(Meta(tipo = "categoria", categoriaId = cats[n], padrao = v, meses = if (n == "Transporte") mapOf(2 to 50000L) else emptyMap()))
        }
        b.salvarMeta(Meta(tipo = "superfluos", pct = true, padrao = 1000))
        b.salvarMeta(Meta(tipo = "fixos", padrao = 200000))
        b.salvarMeta(Meta(tipo = "vezes", sub1 = subs["Restaurante"], sub2 = subs["Delivery"], padrao = 4))
        b.salvarEmprestimo(Emprestimo(0, YearMonth.of(PRIMEIRO_ANO, 2), cats.getValue("Transporte"), cats.getValue("Entretenimento"), 999900))
        val reserva = b.caixinhas().first { it.reserva }
        b.salvarCaixinha(reserva.copy(saldoInicial = 350000))
        val viagem = b.salvarCaixinha(Caixinha(nome = "Viagem", alvo = 600000, prazo = YearMonth.of(PRIMEIRO_ANO, 11)))
        (1..4).forEach { m ->
            val dia = LocalDate.of(PRIMEIRO_ANO, m, 6)
            b.salvar(Lanc(tipo = "investimento", data = dia, descricao = "Depósito mensal", valor = 40000, movimento = "deposito", caixinhaId = reserva.id))
            b.salvar(Lanc(tipo = "investimento", data = dia, descricao = "Passagens", valor = 30000L + m * 5000, movimento = "deposito", caixinhaId = viagem))
        }
        b.salvar(Lanc(tipo = "investimento", data = LocalDate.of(PRIMEIRO_ANO, 2, 20), descricao = "Hotel", valor = 20000, movimento = "resgate", caixinhaId = viagem))
        b.salvar(
            Lanc(
                tipo = "gasto", data = LocalDate.of(PRIMEIRO_ANO, 2, 21), descricao = "Hotel da viagem", valor = 20000, categoriaId = cats["Viagem"],
                subId = subs["Hospedagem"], formaId = b.itens("formas").first { it.nome == "Débito" }.id
            )
        )
    }

    private fun tocar(texto: String) = tela.onAllNodesWithText(texto).onLast().performClick()
    private fun rolarAte(texto: String) = tela.onAllNodesWithText(texto).onFirst().performScrollTo()
    private fun mes(nome: String, atual: YearMonth = mesPadrao()) {
        tocar(nomeMes(atual))
        // O último: a tela de trás pode ter o mesmo texto (parcelas dos próximos meses).
        tela.onAllNodesWithText("$nome $PRIMEIRO_ANO").onLast().performScrollTo().performClick()
        tela.waitForIdle()
    }

    /** Os campos do formulário, de cima para baixo. */
    private fun campo(i: Int) = tela.onAllNodes(hasSetTextAction())[i].performScrollTo()

    @Test
    fun lancarGastoComTetoERepetido() {
        abrir("form")
        foto("01-lancar")
        repeat(2) { vez ->
            campo(0).performTextInput("Pizza de teste")
            campo(1).performTextInput("45,90")
            rolarAte("Escolher").performClick()
            rolarAte("Delivery").performClick()
            rolarAte("Pix").performClick()
            if (vez == 0) foto("02-lancar-preenchido")
            tocar("Salvar gasto")
            tela.waitForIdle()
            if (vez == 1) {
                foto("03-repetido")
                tocar("Salvar mesmo assim")
                tela.waitForIdle()
            }
            tela.onNodeWithText("Gasto salvo").assertExists()
            if (vez == 0) foto("04-tetos-ao-salvar")
            tocar("Novo lançamento")
            tela.waitForIdle()
        }
        assertEquals(2, App.banco!!.lancamentos(YearMonth.from(dataSugerida())).count { it.descricao == "Pizza de teste" })
    }

    @Test
    fun lancarInvestimentoEmOutroMes() {
        abrir("form")
        tocar("🐷 Investimento")
        campo(0).performTextInput("Depósito de teste")
        campo(1).performTextInput("150")
        rolarAte("Escolher").performClick()
        tocar("Viagem")
        mes("Março", YearMonth.from(dataSugerida()))
        foto("05-investimento")
        tocar("Salvar investimento")
        tela.waitForIdle()
        val novo = App.banco!!.lancamentos(YearMonth.of(PRIMEIRO_ANO, 3)).first { it.descricao == "Depósito de teste" }
        assertEquals("deposito", novo.movimento)
        assertEquals(15000L, novo.valor)
        assertEquals(dataSugerida(), novo.data)
    }

    @Test
    @Config(qualifiers = "w360dp-h700dp-480dpi")
    fun telaPequena() {
        abrir("form")
        foto("06-pequena-gasto")
        tocar("Metas")
        mes("Fevereiro")
        foto("07-pequena-metas")
        tocar("Lista")
        foto("08-pequena-lista")
        tocar("Ajustes")
        foto("09-pequena-ajustes")
    }

    /** Tocar em qualquer outro lugar tira a seleção do campo, e com isso o teclado fecha. */
    @Test
    fun tocarForaFechaOTeclado() {
        abrir("form")
        listOf<Pair<String, () -> Unit>>(
            "opção" to { tela.onNodeWithText("Pix").performClick() },
            "título" to { tela.onNodeWithText("Novo lançamento").performClick() },
            "aba" to { tocar("Lançamentos") },
            "subcategoria" to { tocar("Escolher") }
        ).forEach { (onde, tocarFora) ->
            campo(0).performClick().assertIsFocused()
            campo(1).performClick().assertIsFocused()
            tocarFora()
            tela.waitForIdle()
            assertEquals(onde, 0, tela.onAllNodes(isFocused() and hasSetTextAction()).fetchSemanticsNodes().size)
        }
        tela.onNodeWithText("Supermercado").assertExists()
    }

    @Test
    fun metas() {
        abrir("metas")
        mes("Fevereiro")
        foto("10-metas")
        rolarAte("Transporte para Entretenimento")
        foto("11-metas-fim")
        tocar("+ Nova meta")
        foto("12-nova-meta")
        rolarAte("Saúde").performClick()
        campo(0).performTextInput("250")
        foto("13-editar-meta")
        tocar("Salvar meta")
        tela.waitForIdle()
        val saude = App.banco!!.categorias("gasto").first { it.nome == "Saúde" }.id
        assertEquals(25000L, App.banco!!.metas(PRIMEIRO_ANO).first { it.categoriaId == saude }.padrao)
        tela.onAllNodesWithText("Emprestar teto").onLast().performScrollTo().performClick()
        foto("14-emprestar")
        tocar("Cancelar")
        tela.waitForIdle()
        tela.onAllNodesWithText("+ Nova meta").onLast().performScrollTo().performClick()
        rolarAte("Limite de vezes no mês").performClick()
        foto("15-limite-de-vezes")
    }

    @Test
    fun metasVazias() {
        abrir("metas", exemplo = false)
        foto("16-metas-vazias")
    }

    @Test
    fun caixinhas() {
        abrir("metas")
        tocar("🐷 Cofrinhos")
        foto("17-caixinhas")
        tocar("🐷 Reserva de emergência")
        foto("18-editar-reserva")
        rolarAte("Salvar cofrinho").performClick()
        tela.waitForIdle()
        rolarAte("+ Novo cofrinho").performClick()
        campo(0).performTextInput("Carro")
        tela.onAllNodesWithText("opcional").onFirst().assertExists()
        tela.onAllNodesWithText("▾").onLast().performClick()
        foto("19-prazo")
        rolarAte("Dezembro").performClick()
        foto("20-nova-caixinha")
        rolarAte("Salvar cofrinho").performClick()
        tela.waitForIdle()
        assertEquals(YearMonth.of(PRIMEIRO_ANO, 12), App.banco!!.caixinhas().first { it.nome == "Carro" }.prazo)
    }

    @Test
    fun indicadoresDoMes() {
        abrir("ind")
        mes("Fevereiro")
        foto("21-ind-resumo")
        listOf(
            "Fique de olho" to "22-ind-olho", "Gastos por forma de pagamento" to "23-ind-formas", "Gastos fixos x variáveis" to "24-ind-fixos",
            "Compras parceladas" to "25-ind-parceladas", "Ganhos x gastos" to "26-ind-ganhos", "Investimentos do mês" to "27-ind-ganhos-gastos",
            "Saldo no fim do mês: R$ 4.300,00" to "28-ind-investimentos"
        ).forEach { (texto, nome) -> rolarAte(texto); foto(nome) }
        tela.onAllNodesWithText("Alimentação").onLast().performScrollTo().performClick()
        foto("29-detalhe")
        rolarAte("Perfil dos gastos")
        foto("30-detalhe-perfil")
    }

    @Test
    fun indicadoresDoAno() {
        abrir("ind")
        tocar("Ano $PRIMEIRO_ANO")
        foto("31-ano")
        rolarAte("Custo fixo no ano")
        foto("32-ano-evolucao")
        rolarAte("Mapa de calor").performClick()
        rolarAte("Placar das metas")
        foto("33-ano-mapa")
        rolarAte("Cofrinhos no ano")
        foto("34-ano-placar")
        tela.onAllNodesWithText("Viagem").onLast().performScrollTo()
        foto("35-ano-caixinhas")
    }

    @Test
    fun escuroEAmoled() {
        listOf("escuro", "amoled").forEachIndexed { i, tema ->
            abrir("metas", tema)
            foto("4$i-metas-$tema")
            tocar("Indicadores")
            tocar("Ano $PRIMEIRO_ANO")
            foto("4$i-ano-$tema")
            tocar("Lista")
            tocar("Investimentos")
            foto("4$i-lista-$tema")
            tocar("Lançamentos")
            tocar("🐷 Investimento")
            foto("4$i-lancar-$tema")
            tocar("Ajustes")
            foto("4$i-ajustes-$tema")
        }
        assertTrue(App.prefs(tela.activity).getBoolean("amoled", false))
    }

    /** O cadastro oculto continua nos lançamentos antigos, que podem ser editados sem trocar de categoria. */
    @Test
    fun editarComCadastroOculto() {
        abrir("lista")
        val b = App.banco!!
        val g = b.lancamentos(mesPadrao()).first { it.tipo == "gasto" }
        val nome = b.subcategorias().first { it.id == g.subId }.nome
        b.atualizar("subcategorias", g.subId!!, nome, null, false)
        // Primeiro uso há dez dias, sem nenhum backup.
        App.prefs(tela.activity).edit().putLong("primeiroUso", System.currentTimeMillis() - 10L * 24 * 60 * 60 * 1000).apply()
        rolarAte(g.descricao).performClick()
        tela.waitForIdle()
        foto("51-editar-oculta")
        // O aviso de backup atrasado também aparece ao editar.
        tela.onNodeWithText("Você ainda não fez backup.").assertExists()
        tela.onNode(hasText("Salvar alterações") and hasClickAction()).assertIsEnabled().performClick()
        tela.waitForIdle()
        assertEquals(g.subId, b.lancamentos(mesPadrao()).first { it.id == g.id }.subId)
        assertEquals(g.categoriaId, b.lancamentos(mesPadrao()).first { it.id == g.id }.categoriaId)
    }

    @Test
    fun editarEApagar() {
        abrir("lista")
        val antes = App.banco!!.contarLancamentos()
        val primeiro = App.banco!!.lancamentos(mesPadrao()).first { it.tipo == "gasto" }
        rolarAte(primeiro.descricao).performClick()
        foto("50-editar")
        rolarAte("Apagar lançamento").performClick()
        tocar("Apagar")
        tela.waitForIdle()
        assertEquals(antes - 1, App.banco!!.contarLancamentos())
    }

    /** Cada interruptor dos Ajustes tira só o seu item dos Indicadores, e a escolha fica guardada. */
    @Test
    fun ocultarNosIndicadores() {
        abrir("ind")
        val b = App.banco!!
        b.salvarSaldoDaConta(PRIMEIRO_ANO, 150000)
        tela.runOnUiThread { App.versao++ }
        mes("Janeiro")
        val saldo = saldosDoAno(b, PRIMEIRO_ANO).saldo(YearMonth.of(PRIMEIRO_ANO, 1))
        val textos = mapOf(
            ItemIndicador.SALDO_INICIAL to "Inclui R$ 1.500,00 do saldo em 01/01", ItemIndicador.MEDIA_POR_DIA to "Média por dia",
            ItemIndicador.MAIOR_GASTO to "Maior gasto", ItemIndicador.FONTE_PRINCIPAL to "Fonte principal", ItemIndicador.RENDA_LIVRE to "Renda livre",
            ItemIndicador.COMIDA_BENEFICIOS to "Comida paga pelos Benefícios"
        )
        textos.values.forEach { tela.onNodeWithText(it).assertExists() }
        textos.forEach { (item, texto) ->
            tocar("Ajustes")
            rolarAte(item.nome)
            tocar(item.nome)
            tela.waitForIdle()
            assertEquals(setOf(item), App.ocultos)
            if (item == ItemIndicador.MEDIA_POR_DIA) {
                rolarAte("Comida paga pelos Benefícios")
                foto("80-ajustes-indicadores")
            }
            tocar("Indicadores")
            tela.waitForIdle()
            textos.forEach { (outro, t) -> tela.onAllNodesWithText(t).assertCountEquals(if (outro == item) 0 else 1) }
            if (item == ItemIndicador.MEDIA_POR_DIA) {
                rolarAte("Gastos por forma de pagamento")
                foto("81-ind-sem-media")
            }
            tocar("Ajustes")
            rolarAte(item.nome)
            tocar(item.nome)
            tela.waitForIdle()
            assertTrue(App.ocultos.isEmpty())
            tocar("Indicadores")
        }
        tela.runOnUiThread {
            ItemIndicador.entries.forEach { App.mostrar(tela.activity, it, false) }
            App.carregarOcultos(tela.activity)
        }
        tela.waitForIdle()
        assertEquals(ItemIndicador.entries.toSet(), App.ocultos)
        textos.values.forEach { tela.onNodeWithText(it).assertDoesNotExist() }
        tela.onNodeWithText("Renda livre: o recebido sem os Benefícios.").assertDoesNotExist()
        assertEquals(saldo, saldosDoAno(b, PRIMEIRO_ANO).saldo(YearMonth.of(PRIMEIRO_ANO, 1)))
        foto("82-ind-tudo-oculto")
        rolarAte("Ganhos x gastos")
        foto("83-ind-ganhos-oculto")
        // O saldo em 01/01 some também do resumo do ano, e volta ao ligar.
        rolarAte("Ano $PRIMEIRO_ANO").performClick()
        tela.onNodeWithText("Saldo do ano").assertExists()
        tela.onNodeWithText("Inclui R$ 1.500,00 do saldo em 01/01").assertDoesNotExist()
        foto("84-ano-sem-saldo-inicial")
        tela.runOnUiThread { App.mostrar(tela.activity, ItemIndicador.SALDO_INICIAL, true) }
        tela.onNodeWithText("Inclui R$ 1.500,00 do saldo em 01/01").assertExists()
    }

    /** O saldo num número só, com os avisos dentro dele, e o alerta. */
    @Test
    fun saldoUnico() {
        abrir("ind")
        val b = App.banco!!
        gastarAlem(b, 3, 20000)
        tela.runOnUiThread { App.mudou() }
        mes("Janeiro")
        foto("60-saldo-janeiro")
        tocar("Saldo em 01/01: R$ 0,00")
        campo(0).performTextInput("1500")
        foto("61-saldo-da-conta")
        tocar("Salvar saldo")
        tela.waitForIdle()
        assertEquals(150000L, b.saldoDaConta(PRIMEIRO_ANO))
        tela.onNodeWithText("Inclui R$ 1.500,00 do saldo em 01/01").assertExists()
        mes("Fevereiro", YearMonth.of(PRIMEIRO_ANO, 1))
        tela.onNodeWithText("Inclui R$ 200,00 sacados do cofrinho").assertExists()
        foto("62-saldo-com-saque")
        mes("Março", YearMonth.of(PRIMEIRO_ANO, 2))
        tela.onNodeWithText("🔔 Março só está fechando com a sobra de fevereiro").assertExists()
        foto("63-saldo-alerta")
        rolarAte("Renda comprometida")
        foto("64-ganhos-x-gastos")
        rolarAte("Ano $PRIMEIRO_ANO").performClick()
        foto("65-ano-saldo")
        rolarAte("🔔 Só fecha com a sobra do mês anterior ou um saque.")
        foto("66-ano-tabela")
    }

    /** Faz os gastos do mês passarem do recebido em [quanto]. */
    private fun gastarAlem(b: Banco, m: Int, quanto: Long) {
        val s = b.subcategorias().first { it.nome == "Consultas" }
        val valor = Totais(b.lancamentos(YearMonth.of(PRIMEIRO_ANO, m))).let { it.recebido - it.gasto } + quanto
        b.salvar(
            Lanc(
                tipo = "gasto", data = LocalDate.of(PRIMEIRO_ANO, m, 9), descricao = "Cirurgia", valor = valor, categoriaId = s.categoriaId, subId = s.id,
                formaId = b.itens("formas").first { it.nome == "Pix" }.id
            )
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h700dp-480dpi")
    fun saldoEscuroTelaPequena() {
        abrir("ind", "escuro")
        val b = App.banco!!
        val viagem = b.caixinhas().first { it.nome == "Viagem" }.id
        // Janeiro só fecha com um saque; fevereiro fica negativo.
        gastarAlem(b, 1, 30000)
        b.salvar(Lanc(tipo = "investimento", data = LocalDate.of(PRIMEIRO_ANO, 1, 20), descricao = "Aperto", valor = 150000, movimento = "resgate", caixinhaId = viagem))
        gastarAlem(b, 2, 90000)
        tela.runOnUiThread { App.mudou() }
        mes("Janeiro")
        tela.onNodeWithText("🔔 Janeiro só está fechando com o saque do cofrinho").assertExists()
        foto("67-saldo-escuro-saque")
        mes("Fevereiro", YearMonth.of(PRIMEIRO_ANO, 1))
        foto("68-saldo-escuro-negativo")
    }

    @Test
    fun saldoDaContaNosAjustes() {
        abrir("ajustes")
        rolarAte("Informar saldo")
        foto("69-ajustes-conta")
    }

    @Test
    fun backupDeVersaoMaisNova() {
        abrir("ajustes")
        val atv = tela.activity
        val arquivo = File(atv.cacheDir, "novo.db").also { it.delete() }
        fun pedir() {
            tela.runOnUiThread { atv.setContent { Tema { RestaurarBackup(Uri.fromFile(arquivo)) {} } } }
            tela.waitForIdle()
        }
        val b = Banco(arquivo)
        b.db.version = Banco.VERSAO + 1
        b.fechar()
        val antes = App.banco!!.contarLancamentos()
        pedir()
        tela.onNodeWithText("Backup de uma versão mais nova").assertExists()
        foto("70-backup-mais-novo")
        val erro = runCatching { Backup.restaurar(atv, Uri.fromFile(arquivo)) }.exceptionOrNull()
        assertEquals(Backup.MAIS_NOVO, erro?.message)
        assertEquals(antes, App.banco!!.contarLancamentos())
        // Da mesma versão ou de uma anterior, segue para a confirmação de sempre.
        listOf(Banco.VERSAO, Banco.VERSAO - 1).forEach { versao ->
            arquivo.delete()
            Banco(arquivo).also { it.db.version = versao }.fechar()
            tela.runOnUiThread { atv.setContent {} }
            tela.waitForIdle()
            pedir()
            tela.onNodeWithText("Restaurar este backup?").assertExists()
        }
    }

    private val rolavel = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    /** Quanto a tela aberta está rolada. */
    private fun rolagem(): Float {
        tela.waitForIdle()
        return tela.onAllNodes(rolavel).onFirst().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
    }

    /** Arrasta com o dedo e devolve onde parou. */
    private fun arrastar(): Float {
        tela.onAllNodes(rolavel).onFirst().performTouchInput { swipeUp() }
        return rolagem().also { assertTrue("não rolou", it > 0f) }
    }

    /** Trocar de aba, ou voltar de uma tela de dentro, mantém a posição de cada aba. */
    @Test
    fun manterARolagem() {
        abrir("ind")
        // A parte escolhida e o que foi aberto também ficam: sem eles a posição cairia em outro conteúdo.
        tocar("Ano $PRIMEIRO_ANO")
        val ind = arrastar()
        foto("90-rolagem-antes")
        val abas = listOf("Lista", "Metas", "Ajustes")
        val posicoes = abas.associateWith { tocar(it); assertEquals(it, 0f, rolagem()); arrastar() }
        abas.reversed().forEach { tocar(it); assertEquals(it, posicoes.getValue(it), rolagem()) }
        tocar("Indicadores")
        assertEquals(ind, rolagem())
        foto("91-rolagem-depois")
        tocar("Lançamentos")
        tocar("Indicadores")
        assertEquals(ind, rolagem())
    }

    /** A edição e os cadastros abrem no topo, e a tela de trás volta onde estava. */
    @Test
    @Config(qualifiers = "w360dp-h700dp-480dpi")
    fun voltarOndeEstava() {
        abrir("lista")
        val primeiro = App.banco!!.lancamentos(mesPadrao()).last { it.tipo == "gasto" }
        rolarAte(primeiro.descricao)
        val lista = rolagem()
        assertTrue(lista > 0f)
        tela.onAllNodesWithText(primeiro.descricao).onFirst().performClick()
        assertEquals(0f, rolagem())
        tela.runOnUiThread { tela.activity.onBackPressedDispatcher.onBackPressed() }
        assertEquals(lista, rolagem())
        tocar("Ajustes")
        rolarAte(tituloCadastro("formas"))
        val ajustes = rolagem()
        assertTrue(ajustes > 0f)
        tocar(tituloCadastro("formas"))
        assertEquals(0f, rolagem())
        tela.runOnUiThread { tela.activity.onBackPressedDispatcher.onBackPressed() }
        assertEquals(ajustes, rolagem())
    }

    /** 2028 fica escondido até o mês de liberação; mudando o mês nos Ajustes, aparece ou some na hora. */
    @Test
    fun anoNovoEscondido() {
        relogio = { LocalDate.of(2027, 8, 10) }
        abrir("ind")
        tela.onNodeWithText("Agosto 2027").assertExists()
        tela.onNodeWithText("2028").assertDoesNotExist()
        foto("80-2028-escondido")
        repeat(4) { tela.onNodeWithContentDescription("Próximo mês").performClick() }
        tela.onNodeWithText("Dezembro 2027").assertExists()
        tela.onNodeWithContentDescription("Próximo mês").assertIsNotEnabled()
        listOf("Lista", "Metas").forEach {
            tocar(it)
            tela.onNodeWithText("2028").assertDoesNotExist()
        }
        tocar("Ajustes")
        rolarAte("Liberar a configuração de 2028")
        foto("84-ajustes-liberacao")
        // Liberando antes, 2028 aparece.
        rolarAte("Mudar o mês").performClick()
        foto("85-liberacao-mes")
        tocar("Agosto 2027")
        tocar("Indicadores")
        tela.onNodeWithContentDescription("Próximo mês").performClick()
        tela.onNodeWithText("Janeiro 2028").assertExists()
        rolarAte("📅 2028 ainda não começou").performClick()
        tela.onNodeWithText("Para configurar").assertDoesNotExist()
        foto("82-2028-aviso-fechado")
        rolarAte("📅 2028 ainda não começou").performClick()
        tocar("Metas")
        rolarAte("Usar as mesmas de 2027").performClick()
        val b = App.banco!!
        assertEquals(b.metas(2027).count { it.padrao != null }, b.metas(2028).size)
        tela.waitForIdle()
        tela.onNodeWithText("Usar as mesmas de 2027").assertDoesNotExist()
        foto("86-2028-metas-copiadas")
        // Adiando de novo, 2028 some e a tela passa para 2027, no mesmo mês.
        tocar("Ajustes")
        rolarAte("Mudar o mês").performClick()
        tocar("Dezembro 2027")
        tocar("Indicadores")
        tela.onNodeWithText("2028").assertDoesNotExist()
        tela.onNodeWithText("Janeiro 2027").assertExists()
    }

    @Test
    fun anoNovoLiberado() {
        relogio = { LocalDate.of(2027, 12, 5) }
        abrir("metas")
        tocar("2028")
        foto("87-2028-liberado")
        // Trocar o ano mantém o mês.
        tela.onNodeWithText("Dezembro 2028").performScrollTo().assertExists()
        rolarAte("Começar do zero").performClick()
        tela.onNodeWithText("Começar do zero").assertDoesNotExist()
        rolarAte("Usar as mesmas de 2027").assertIsEnabled()
        assertTrue(App.banco!!.metas(2028).isEmpty())
        rolarAte("Corrigir saldo").performClick()
        foto("88-2028-saldo")
    }

    @Test
    fun anoNovoComecou() {
        relogio = { LocalDate.of(2028, 1, 3) }
        abrir("ind")
        tela.onNodeWithText("Janeiro 2028").assertExists()
        foto("89-2028-comecou")
        rolarAte("Entendi, não mostrar mais").performClick()
        tela.onNodeWithText("2028 começou", substring = true).assertDoesNotExist()
        foto("90-2028-janeiro")
        rolarAte("Fique de olho")
        foto("91-2028-fique-de-olho")
        rolarAte("Ano 2028").performClick()
        foto("92-ano-2028")
        // 2029 fica escondido até dezembro.
        tela.onNodeWithText("2029").assertDoesNotExist()
    }

    @Test
    fun anoNovoFechadoNoEscuro() {
        relogio = { LocalDate.of(2028, 1, 3) }
        abrir("ind", "escuro")
        rolarAte("📅 2028 começou").performClick()
        tela.onNodeWithText("Para configurar").assertDoesNotExist()
        foto("93-2028-fechado-escuro")
    }

    /** Antes da liberação, o campo Mês só tem 2027; depois, dá para escolher o ano. */
    @Test
    fun lancarNoAnoNovo() {
        relogio = { LocalDate.of(2027, 11, 5) }
        abrir("form")
        tocar("Novembro 2027")
        tela.onNodeWithText("2028").assertDoesNotExist()
        tocar("Novembro 2027")
        relogio = { LocalDate.of(2027, 12, 5) }
        tocar("Ajustes")
        tocar("Lançamentos")
        tocar("Dezembro 2027")
        tocar("2028")
        foto("94-lancar-2028")
        tocar("Janeiro 2028")
        tela.onNodeWithText("Janeiro 2028").assertExists()
        foto("95-form-2028")
    }

    @Test
    fun coresDeDestaque() {
        fun cor(nome: String) = tela.runOnUiThread { App.trocarDestaque(tela.activity, DESTAQUES.first { it.nome == nome }) }
        DESTAQUES.forEach { c ->
            abrir("ajustes")
            cor(c.nome)
            foto("70-cor-${c.nome}")
        }
        listOf("Verde", "Amarelo").forEach { n ->
            abrir("ajustes")
            cor(n)
            listOf("escuro", "amoled").forEach { tema ->
                abrir("ajustes", tema)
                foto("72-$tema-$n")
            }
        }
    }

    /** Quem usava uma cor que saiu cai na que entrou no lugar, e o ícone nunca some: sempre há exatamente um atalho ligado. */
    @Test
    fun coresQueSairam() {
        val atv = tela.activity
        val pm = atv.packageManager
        fun atalho(nome: String) = ComponentName(atv.packageName, "com.experimentoslcs.financas.basededados.Icone$nome")
        fun ligados() = (DESTAQUES.map { it.nome } + DESTAQUES_ANTIGOS.keys).filter {
            when (pm.getComponentEnabledSetting(atalho(it))) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> it == "Verde"
                else -> false
            }
        }
        // Todo atalho citado existe no manifesto, com ícone e abertura próprios.
        (DESTAQUES.map { it.nome } + DESTAQUES_ANTIGOS.keys).forEach { pm.getActivityInfo(atalho(it), PackageManager.MATCH_DISABLED_COMPONENTS) }
        DESTAQUES.forEach {
            assertTrue(it.nome, atv.resources.getIdentifier("Abertura" + it.nome, "style", atv.packageName) != 0)
            assertEquals(it.nome, it.base.toArgb(), atv.getColor(atv.resources.getIdentifier("icone_" + it.nome.lowercase(), "color", atv.packageName)))
        }
        DESTAQUES_ANTIGOS.forEach { (antiga, nova) ->
            App.prefs(atv).edit().putString("destaque", antiga).apply()
            DESTAQUES.forEach { pm.setComponentEnabledSetting(atalho(it.nome), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP) }
            pm.setComponentEnabledSetting(atalho(antiga), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            tela.runOnUiThread { App.carregarTema(atv) }
            assertEquals(nova, App.destaque.nome)
            assertEquals(listOf(antiga), ligados())
            App.acertarIcone(atv)
            assertEquals(listOf(nova), ligados())
        }
        assertEquals("Verde", destaqueSalvo(null).nome)
        assertEquals("Rosa", destaqueSalvo("Rosa").nome)
    }
}
