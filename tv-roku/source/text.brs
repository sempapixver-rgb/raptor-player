' Textos legais e rotulos exibidos no canal (portugues / ingles).
' O idioma segue a configuracao de idioma do dispositivo Roku.

function uiStrings() as Object
  if isEnglishApp() then
    return {
      termsTitle: "TERMS OF USE"
      termsNext: "Continue"
      termsNextFinal: "Accept and continue"
      termsHint: "Use the remote to navigate. Press OK to continue."
      activateTitle: "ACTIVATE YOUR TV"
      activateSubtitle: "This is only a video player. You enter your lists on the website."
      deviceCodeLabel: "THIS DEVICE CODE"
      activateInfo: "Open the website on your phone or computer, enter this code and register your list. Then choose Activate TV to see the QR Code."
      activateButton: "Activate TV"
      demoButton: "Test the player"
      qrTitle: "ACTIVATE TV"
      closeButton: "Close"
      videoBadge: "VIDEO"
      playLabel: "Play"
      pauseLabel: "Pause"
      previousLabel: "Previous"
      nextLabel: "Next"
      loading: "Loading..."
      errorTitle: "VIDEO COULD NOT BE PLAYED"
      errorSub: "Check whether the video is still available."
      retry: "Try again"
    }
  end if
  return {
    termsTitle: "TERMOS DE USO"
    termsNext: "Continuar"
    termsNextFinal: "Aceitar e continuar"
    termsHint: "Use o controle para navegar. OK para continuar."
    activateTitle: "ATIVE SUA TV"
    activateSubtitle: "Este e apenas um tocador de video. Voce informa as listas no site."
    deviceCodeLabel: "CODIGO DESTE APARELHO"
    activateInfo: "Acesse o site no celular ou computador, informe este codigo e cadastre sua lista. Depois use Ativar TV para ver o QR Code."
    activateButton: "Ativar TV"
    demoButton: "Testar o player"
    qrTitle: "ATIVAR TV"
    closeButton: "Fechar"
    videoBadge: "VIDEO"
    playLabel: "Reproduzir"
    pauseLabel: "Pausar"
    previousLabel: "Anterior"
    nextLabel: "Proximo"
    loading: "Carregando..."
    errorTitle: "NAO FOI POSSIVEL REPRODUZIR"
    errorSub: "Verifique se o video continua disponivel."
    retry: "Tentar novamente"
  }
end function

function termsText() as String
  if isEnglishApp() then return termsTextEn()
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

function termsTextEn() as String
  parts = []
  parts.Push("TERMS OF USE AND LIABILITY NOTICE")
  parts.Push("Version 2 - updated November 2026")
  parts.Push("")
  parts.Push("1. WHAT RAPTOR PLAYER IS")
  parts.Push("Raptor Player is only a video player. It does not provide, host, distribute, sell, stream or recommend channels, movies, series or any other content.")
  parts.Push("")
  parts.Push("2. SAMPLE VIDEOS")
  parts.Push("To test the player, the app plays four public sample videos hosted on the developer's releases page. No account or credentials are needed.")
  parts.Push("")
  parts.Push("3. DEVICE REGISTRATION")
  parts.Push("The code shown on the screen identifies only this device on the website. No access details are typed on the remote, and the code can be registered again at any time.")
  parts.Push("")
  parts.Push("4. PRIVACY")
  parts.Push("The app does not request the camera, microphone, location, contacts or purchases. The device code and usage preferences stay on the device. We do not sell or share data.")
  parts.Push("")
  parts.Push("5. CUSTOMER RESPONSIBILITY")
  parts.Push("All responsibility for the use of the device, for the code entered and for the videos played is entirely the customer's. Raptor Player is not responsible for how the customer uses the app and gives no warranty about videos obtained outside the app.")
  parts.Push("")
  parts.Push("6. ACCEPTANCE")
  parts.Push("By registering the device or selecting Accept and continue, you confirm that you have read and agree to these terms and take full responsibility for your use of the app and the content you play.")
  parts.Push("")
  parts.Push("Questions about these terms can be sent through the official website: raptor-player.netlify.app")
  return JoinStrings(parts, Chr(10))
end function

function privacyText() as String
  if isEnglishApp() then return privacyTextEn()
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

function privacyTextEn() as String
  parts = []
  parts.Push("PRIVACY")
  parts.Push("")
  parts.Push("Raptor Player does not collect, sell or share personal data.")
  parts.Push("")
  parts.Push("Lists, favorites and history stay only on this device. Any credentials you enter are used only to access the server you chose.")
  parts.Push("")
  parts.Push("When you register through the website, the device code and the configuration you submit are stored on the activation server to deliver the list to this TV. No viewing data is sent.")
  parts.Push("")
  parts.Push("Clearing the app data removes the local information from this device.")
  return JoinStrings(parts, Chr(10))
end function

function aboutText() as String
  if isEnglishApp() then return aboutTextEn()
  parts = []
  parts.Push("RAPTOR PLAYER")
  parts.Push("Versao 1.2.2 - Roku")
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

function aboutTextEn() as String
  parts = []
  parts.Push("RAPTOR PLAYER")
  parts.Push("Version 1.2.2 - Roku")
  parts.Push("")
  parts.Push("Video player for Xtream Codes and M3U lists.")
  parts.Push("")
  parts.Push("Features:")
  parts.Push("- Website activation with device code and QR Code")
  parts.Push("- Saved lists (up to 8)")
  parts.Push("- Live channels, movies and series")
  parts.Push("- Favorites, recents and search")
  parts.Push("- HLS player with resume for movies and series")
  parts.Push("")
  parts.Push("This app provides no content. All content comes from the list entered by the user.")
  parts.Push("")
  parts.Push("Website: raptor-player.netlify.app")
  return JoinStrings(parts, Chr(10))
end function
