package com.experimentoslcs.financas.basededados

import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.compose.runtime.SideEffect
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        App.iniciar(this)
        Backup.agendarLembrete(this)
        App.carregarTema(this)
        App.carregarOcultos(this)
        App.carregarAnimar(this)
        // Aberto de novo (e não só girado), os gráficos voltam a se animar uma vez.
        if (savedInstanceState == null) Vistos.esquecer()
        Anos.carregar(this)
        setContent {
            Tema {
                // Barra de status na cor de destaque escolhida.
                val cor = animateColorAsState(Destaque, tween(350), label = "barra de status").value.toArgb()
                val iconesEscuros = SobreDestaque != Color.White
                SideEffect {
                    window.statusBarColor = cor
                    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = iconesEscuros
                }
                Raiz()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Se o financas.db da pasta foi trocado por fora (ex.: pelo app Arquivos), recarrega.
        if (App.banco != null) runCatching { App.carregar(this) }
    }

    override fun onStop() {
        super.onStop()
        // Troca o ícone só quando o usuário sai do app (com o app aberto o Android fecharia a janela).
        // Não troca ao girar a tela nem ao recriar a tela por mudança de configuração.
        if (!isChangingConfigurations) runCatching { App.acertarIcone(applicationContext) }
    }
}

@Composable
fun Raiz() {
    val ctx = LocalContext.current
    var estado by remember { mutableStateOf<String?>("carregando") }
    var temBackups by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        estado = try {
            App.carregar(ctx)
        } catch (e: Exception) {
            "erro:" + e.message
        }
        temBackups = Backup.temPasta(ctx)
    }
    // Com as duas pastas prontas: backup do dia e lista de backups pronta para os Ajustes.
    LaunchedEffect(estado, temBackups) {
        if (estado == null && temBackups) {
            runCatching { Backup.automaticoDoDia(ctx) }
            Backup.atualizar(ctx)
        }
    }
    when {
        App.banco != null && estado == null -> if (temBackups) TelaPrincipal() else TelaPastaBackups { temBackups = true }
        estado == "carregando" -> Column(Modifier.fillMaxSize()) { Cabecalho("Finanças") }
        else -> TelaPasta(estado) { estado = null }
    }
}

@Composable
private fun Pagina(titulo: String, conteudo: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Cabecalho(titulo)
        Column(
            Modifier
                .fillMaxSize()
                .deslizando(0, aoAbrir = true)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) { conteudo() }
    }
}

/** Escolha da pasta (1ª vez, ou quando o app perdeu o acesso). O app só acessa essa e a de backups. */
@Composable
fun TelaPasta(motivo: String?, aoPronto: () -> Unit) {
    val ctx = LocalContext.current
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                aviso(ctx, App.escolherPasta(ctx, uri))
                aoPronto()
            } catch (e: Exception) {
                aviso(ctx, "Não deu certo: ${e.message}")
            }
        }
    }
    Pagina("Onde guardar o banco?") {
        when {
            motivo == "semAcesso" -> AvisoAmarelo("O app perdeu o acesso à pasta ${App.nomePasta(ctx)}. Escolha a pasta de novo.")
            motivo == "invalido" -> AvisoAmarelo("O financas.db da pasta não abre. Escolha outra pasta ou restaure um backup depois.")
            motivo != null && motivo.startsWith("erro:") -> AvisoAmarelo("Não consegui abrir o banco: " + motivo.removePrefix("erro:"))
        }
        CartaoCfg {
            Text(
                "O app guarda o banco numa pasta do celular que você escolhe. Dentro dela fica o arquivo " +
                    "financas.db (o banco em uso). Em seguida, você escolhe outra pasta para os backups.",
                fontSize = 16.sp
            )
            Text(
                "Sugestão: em Documentos, crie uma pasta Finanças e escolha ela. Se a pasta já tiver um financas.db " +
                    "(como o da versão anterior do app, em Documentos/Finanças), ele é aberto.",
                fontSize = 14.sp, color = Suave
            )
        }
        Botao("Escolher a pasta") { escolher.launch(App.inicioSeletor) }
    }
}

/** Escolha da pasta de backups (1ª vez, ou quando o app perdeu o acesso). Fica fora da pasta do app. */
@Composable
fun TelaPastaBackups(aoPronto: () -> Unit) {
    val ctx = LocalContext.current
    val perdeu = remember { Backup.arvore(ctx) }
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                aviso(ctx, Backup.escolherPasta(ctx, uri))
                aoPronto()
            } catch (e: Exception) {
                aviso(ctx, "Não deu certo: ${e.message}")
            }
        }
    }
    Pagina("Onde guardar os backups?") {
        if (perdeu != null) AvisoAmarelo("O app perdeu o acesso à pasta ${App.nomePasta(ctx, perdeu)}. Escolha a pasta de novo.")
        CartaoCfg {
            Text(
                "Os backups ficam numa pasta só deles, fora da pasta do app (${App.nomePasta(ctx)}). Dá para trocar depois em Ajustes.",
                fontSize = 16.sp
            )
            Text(
                "Sugestão: em Documentos, crie uma pasta Backups Finanças e escolha ela. Se a pasta do app tiver a subpasta " +
                    "Backups, os backups dela são movidos para a pasta nova.",
                fontSize = 14.sp, color = Suave
            )
        }
        Botao("Escolher a pasta de backups") { escolher.launch(App.inicioSeletor) }
    }
}
