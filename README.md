# Finanças

App Android nativo (Kotlin + Jetpack Compose) com banco **SQLite** guardado numa pasta comum do celular
escolhida pelo usuário (sugestão `Documentos/Finanças`). O app só tem permissão para essa pasta e para a de backups (seletor do Android, sem
"acesso a todos os arquivos"); como o Android não entrega um arquivo de verdade, o SQLite trabalha numa cópia interna que é
regravada no `financas.db` da pasta a cada mudança, e recarregada se o arquivo da pasta for trocado por fora.

- **Baixar o APK:** https://github.com/CaudaDeGato/financas/releases/latest (tocar no arquivo `financas-2.0.X.apk`)
- Backups: pasta própria, escolhida pelo usuário, fora da pasta do app e trocável em Ajustes (sugestão `Documentos/Backups Finanças`). Os da antiga subpasta `Backups` são movidos para ela: o app copia todos, confere e só então apaga. Nome: `financas-AAAA-MM-DD-HHMMSS.db` (cópia via `VACUUM INTO`). Ajustes lista os backups com data e hora e permite restaurar, enviar e excluir.

## O outro app: Finanças M3
O [Finanças M3](https://github.com/CaudaDeGato/financas-m3) tem as **mesmas funcionalidades**, com interface em Material 3 Expressive. São dois apps independentes, que podem ficar instalados juntos. `Banco.kt`, `Contas.kt` e `Comum.kt` são iguais nos dois, salvo o nome do arquivo do banco, comentários e a palavra cofrinho; ao mudar uma conta aqui, mudar lá também. Na tela, o Finanças diz "cofrinho" e o M3 diz "caixinha"; tabelas e código usam caixinha nos dois.

O banco está na versão 7 nos dois (atualize os dois apps antes de trocar backups), então o backup de um pode ser restaurado no outro.

## Versões
O GitHub Actions (`.github/workflows/apk.yml`) testa e compila cada PR, e publica `v2.0.X` em Releases a cada mudança de código na `main`. Para o APK instalar por cima do anterior sem perder dados, não mudar:

- o nome interno (`applicationId`), `com.financas.simples` desde a 1.0.13;
- a chave de assinatura, que fica só nos segredos do repositório (`KEYSTORE_B64` e `KEYSTORE_SENHA`), nunca no código;
- o `versionCode` sempre crescente (1000 + nº da compilação).

Os dois apps têm sempre o **mesmo número de versão**, desde a 1.0.15. Ao publicar um, publicar também o outro; se nele nada mudou, basta rodar o workflow na `main` (Actions › Run workflow), que sobe a versão com o mesmo código.

## Banco (`financas.db`)
| Tabela | Colunas principais |
|---|---|
| `lancamentos` | tipo (gasto, ganho, investimento), data, mes (AAAA-MM em que conta), descricao, valor_centavos, categoria_id, subcategoria_id, forma_id, parcela, de, observacao, assinatura, fixo, superfluo (0/1), movimento (deposito/resgate), caixinha_id |
| `categorias` | tipo (gasto/ganho), nome, cor, ordem, ativa |
| `subcategorias` | categoria_id, nome, ordem, ativa |
| `formas` | nome, cor, ordem, ativa (a coluna caixinha não é mais usada) |
| `caixinhas` | nome, alvo_centavos, prazo, saldo_inicial_centavos, saldo_real_centavos, saldo_real_em, reserva, meses_reserva, ordem, ativa |
| `metas` / `metas_mes` | tipo, categoria_id, sub1_id, sub2_id, pct, padrao, ano (cada ano tem as suas) / valor próprio de um mês |
| `conta` | saldo da conta em 01/01 de cada ano, só se foi informado; senão vale a sobra de dezembro |
| `emprestimos` | mes, de_id, para_id, valor_centavos (teto emprestado entre categorias) |

Bancos e backups das versões anteriores são convertidos ao abrir.

Saldo do mês = saldo do mês anterior + recebido + saques dos cofrinhos − gasto − guardado; janeiro começa com a sobra de dezembro, ou com o saldo da conta em 01/01, se ele foi informado. O saldo anterior e os saques não são ganhos. O saldo do ano é o de dezembro, nunca a soma dos meses. Nada disso é gravado: a conta é refeita dos lançamentos (`Saldos`, em `Contas.kt`).

Indicadores. Mês: resumo, metas, Fique de olho (vs. mês anterior), categorias (tocar abre o detalhe), formas de pagamento, assinaturas x avulsos, fixos x variáveis, essenciais x supérfluos, faturas e parceladas, ganhos, ganhos x gastos e investimentos. Ano: resumo com saldo projetado, evolução, custo fixo, categorias em cada mês (barras ou mapa de calor), placar das metas e cofrinhos.

Nos Ajustes, interruptores ocultam seis itens dos Indicadores (saldo em 01/01, em janeiro e no resumo do ano, média por dia, maior gasto, fonte principal, renda livre e comida paga pelos Benefícios). A escolha fica no celular (`ItemIndicador`, em `Comum.kt`), fora do banco e dos backups, e não muda nenhuma conta.

Os gráficos e as barras só se animam na primeira vez em que aparecem desde que o app abriu (cada mês conta como um lugar novo; `Vistos` e `Lugar`, em `Animacoes.kt`). Outro interruptor dos Ajustes desliga todas as animações (`Velocidade`, ligada às telas em `Aplicativo.kt`).

## Anos
O app começa em 2027. O ano seguinte fica escondido até o mês de liberação: dezembro do ano anterior, ou outro mês dele escolhido nos Ajustes. Daí em diante aparece o botão de ano (2027 | 2028), com um aviso do que configurar. O ano novo começa sem metas; dois botões copiam as do ano anterior (só o valor de todo mês) ou começam do zero. As regras estão em `Anos.kt` e a tela em `AnoNovo.kt`; a liberação e o aviso dispensado ficam no celular, fora do banco e dos backups. Nos testes, `relogio` troca o dia de hoje.

## Testes
`gradle testDebugUnitTest` confere as contas, a conversão do banco e o percurso pelas telas, e guarda uma imagem de cada tela em `app/build/telas`.

## Licenças
O código está aqui só para consulta e não tem licença de reutilização. As fontes Montserrat e Roboto usam a SIL Open Font License (`licencas/`).
