' Textos legais exibidos no canal.

function termsText() as String
  parts = []
  parts.Push("TEXTO DE USO E AVISO DE RESPONSABILIDADE")
  parts.Push("Versao 2 - atualizado em novembro de 2026")
  parts.Push("")
  parts.Push("1. O QUE E O RAPTOR PLAYER")
  parts.Push("O Raptor Player e apenas um tocador de video (media player). Nao fornecemos, hospedamos, distribuimos, vendemos, transmitimos nem indicamos canais, filmes, series ou qualquer outro conteudo.")
  parts.Push("")
  parts.Push("2. ORIGEM DO CONTEUDO")
  parts.Push("Todo o conteudo exibido vem de videos, links ou servidores informados exclusivamente pelo usuario. Nao temos vinculo, parceria ou responsabilidade sobre esses provedores ou sobre o material que eles oferecem.")
  parts.Push("")
  parts.Push("3. RESPONSABILIDADE DO USUARIO")
  parts.Push("O usuario declara que possui as autorizacoes, assinaturas e licencas necessarias para reproduzir o conteudo que cadastra, sendo o unico responsavel por ele e pelo uso que faz do aplicativo.")
  parts.Push("")
  parts.Push("4. ISENCAO DE RESPONSABILIDADE")
  parts.Push("Nao nos responsabilizamos por conteudo ilegal, violacao de direitos autorais, indisponibilidade, qualidade, cobrancas, bloqueios ou qualquer dano decorrente do uso de videos e links de terceiros.")
  parts.Push("")
  parts.Push("5. PRIVACIDADE")
  parts.Push("Seus acessos e credenciais ficam salvos neste aparelho. Quando voce usa a ativacao pelo site, esses dados tambem ficam guardados no servidor de ativacao apenas para configurar o aplicativo. Nao vendemos, nao compartilhamos e nao temos acesso ao que voce assiste.")
  parts.Push("")
  parts.Push("6. ATIVACAO PELO SITE")
  parts.Push("A ativacao e feita pelo codigo exibido na TV. O codigo identifica apenas o aparelho para entregar a configuracao que voce mesmo informou. Voce pode substituir a configuracao a qualquer momento ativando novamente o mesmo codigo.")
  parts.Push("")
  parts.Push("7. ACEITE")
  parts.Push("Ao ativar o aplicativo ou selecionar Aceitar e continuar, voce confirma que leu e concorda com estes termos e assume total responsabilidade pelo uso do aplicativo e pelo conteudo que nele reproduzir.")
  parts.Push("")
  parts.Push("Duvidas sobre estes termos devem ser tratadas com o fornecedor do acesso utilizado no aparelho.")
  return JoinStrings(parts, Chr(10))
end function

function privacyText() as String
  parts = []
  parts.Push("PRIVACIDADE")
  parts.Push("")
  parts.Push("O Raptor Player nao coleta, vende nem compartilha dados pessoais.")
  parts.Push("")
  parts.Push("As listas, favoritos e o historico ficam salvos somente neste aparelho. As credenciais informadas sao usadas apenas para acessar o servidor que voce escolheu.")
  parts.Push("")
  parts.Push("Na ativacao pelo site, o codigo do aparelho e a configuracao enviada ficam guardados no servidor de ativacao para entregar a lista a esta TV. Nenhum dado de audiencia e enviado.")
  parts.Push("")
  parts.Push("Ao sair da conta ou limpar os dados, as informacoes locais sao apagadas deste aparelho.")
  return JoinStrings(parts, Chr(10))
end function

function aboutText() as String
  parts = []
  parts.Push("RAPTOR PLAYER")
  parts.Push("Versao 1.0.0 - Roku")
  parts.Push("")
  parts.Push("Tocador de video para listas Xtream Codes e M3U.")
  parts.Push("")
  parts.Push("Recursos:")
  parts.Push("- Ativacao pelo site com codigo e QR Code")
  parts.Push("- Listas salvas (ate 8)")
  parts.Push("- Canais ao vivo, filmes e series")
  parts.Push("- Favoritos, recentes e busca")
  parts.Push("- Player HLS com retomada em filmes e series")
  parts.Push("")
  parts.Push("Este aplicativo nao fornece conteudo. Todo o conteudo vem da lista informada pelo usuario.")
  parts.Push("")
  parts.Push("Site: raptor-player.netlify.app")
  return JoinStrings(parts, Chr(10))
end function
