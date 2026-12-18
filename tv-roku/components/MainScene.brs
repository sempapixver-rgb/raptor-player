' Raptor Player - edicao de loja (Roku)
' Fluxo identico ao app da loja LG v1.2.2:
' termos -> codigo do aparelho + QR -> ativacao -> player com videos de exemplo.

function init() as Void
  m.termsScreen = m.top.FindNode("termsScreen")
  m.activateScreen = m.top.FindNode("activateScreen")
  m.qrModal = m.top.FindNode("qrModal")
  m.playerScreen = m.top.FindNode("playerScreen")
  m.overlay = m.top.FindNode("playerOverlay")
  m.loading = m.top.FindNode("playerLoading")
  m.errorBox = m.top.FindNode("playerError")
  m.video = m.top.FindNode("video")
  m.loadTimer = m.top.FindNode("loadTimer")
  m.hideTimer = m.top.FindNode("hideTimer")

  m.termsNext = m.top.FindNode("termsNext")
  m.btnActivate = m.top.FindNode("btnActivate")
  m.btnActivateClose = m.top.FindNode("btnActivateClose")
  m.btnDemo = m.top.FindNode("btnDemo")
  m.btnPlay = m.top.FindNode("btnPlay")
  m.btnPrev = m.top.FindNode("btnPrevPlay")
  m.btnNext = m.top.FindNode("btnNextPlay")
  m.btnRetry = m.top.FindNode("btnRetryPlay")
  m.termsLabel = m.top.FindNode("termsPage")
  m.progressFill = m.top.FindNode("progressFill")
  m.timeNow = m.top.FindNode("timeNow")
  m.timeEnd = m.top.FindNode("timeEnd")
  m.playerTitle = m.top.FindNode("playerTitle")
  m.errorSub = m.top.FindNode("playerErrorSub")

  ' Idioma do dispositivo (pt_BR ou ingles) em todos os rotulos.
  m.ui = uiStrings()
  m.top.FindNode("termsTitle").text = m.ui.termsTitle
  m.top.FindNode("termsHint").text = m.ui.termsHint
  m.top.FindNode("actTitle").text = m.ui.activateTitle
  m.top.FindNode("actSubtitle").text = m.ui.activateSubtitle
  m.top.FindNode("codeLabel").text = m.ui.deviceCodeLabel
  m.top.FindNode("actInfo").text = m.ui.activateInfo
  m.top.FindNode("qrModalTitle").text = m.ui.qrTitle
  m.top.FindNode("playerBadge").text = m.ui.videoBadge
  m.top.FindNode("playerLoadingText").text = m.ui.loading
  m.top.FindNode("playerErrorTitle").text = m.ui.errorTitle
  m.btnActivate.text = m.ui.activateButton
  m.btnActivateClose.text = m.ui.closeButton
  m.btnDemo.text = m.ui.demoButton
  m.btnRetry.text = m.ui.retry
  m.errorSub.text = m.ui.errorSub

  m.termsNext.ObserveField("buttonSelected", "onTermsNext")
  m.btnActivate.ObserveField("buttonSelected", "onActivate")
  m.btnActivateClose.ObserveField("buttonSelected", "onActivateClose")
  m.btnDemo.ObserveField("buttonSelected", "onDemo")
  m.btnPlay.ObserveField("buttonSelected", "onPlay")
  m.btnPrev.ObserveField("buttonSelected", "onPrev")
  m.btnNext.ObserveField("buttonSelected", "onNext")
  m.btnRetry.ObserveField("buttonSelected", "onRetry")

  m.video.ObserveField("state", "onVideoState")
  m.video.ObserveField("time", "onVideoTime")
  m.video.ObserveField("duration", "onVideoTime")
  m.loadTimer.ObserveField("timerFired", "onLoadTimer")
  m.hideTimer.ObserveField("timerFired", "onHideTimer")

  m.termsPage = 0
  m.termsPageCount = termsPageCount(termsText(), 11)
  m.demoIndex = -1
  m.demoMode = false
  m.started = false
  m.isLive = false
  m.currentUrl = ""
  m.currentTitle = ""

  ' Deep link tem prioridade: entra direto no video, sem telas no meio.
  link = m.top.deepLink
  if link <> invalid then
    if handleDeepLink(link) then return
  end if

  if storeTermsAccepted() then
    showActivate()
  else
    showTermsPage()
    m.termsScreen.visible = true
    m.termsNext.setFocus(true)
  end if
end function

' ---------------------------------------------------------------- termos

function termsPageCount(text as String, perPage as Integer) as Integer
  lines = Split(text, Chr(10))
  n = lines.Count()
  if n <= 0 then return 1
  return Int((n - 1) / perPage) + 1
end function

sub showTermsPage()
  lines = Split(termsText(), Chr(10))
  per = 11
  start = m.termsPage * per
  out = []
  for i = start to start + per - 1
    if i >= lines.Count() then exit for
    out.Push(lines[i])
  end for
  m.termsLabel.text = JoinStrings(out, Chr(10))
  if m.termsPage >= m.termsPageCount - 1 then
    m.termsNext.text = m.ui.termsNextFinal
  else
    m.termsNext.text = m.ui.termsNext
  end if
end sub

sub onTermsNext(event as Object)
  if not event.GetData() then return
  if m.termsPage < m.termsPageCount - 1 then
    m.termsPage = m.termsPage + 1
    showTermsPage()
    return
  end if
  storeAcceptTerms()
  showActivate()
end sub

' -------------------------------------------------------------- ativacao

sub showActivate()
  m.termsScreen.visible = false
  m.qrModal.visible = false
  m.playerScreen.visible = false
  m.activateScreen.visible = true

  code = deviceCode()
  m.top.FindNode("macCode").text = code
  m.top.FindNode("activateCode").text = code
  m.top.FindNode("qr").text = siteLinkFor(code)
  m.top.FindNode("qrBig").text = siteLinkFor(code)
  m.btnActivate.setFocus(true)
end sub

sub onActivate(event as Object)
  if not event.GetData() then return
  if not m.qrModal.visible then
    m.qrModal.visible = true
    m.btnActivateClose.setFocus(true)
  end if
end sub

sub onActivateClose(event as Object)
  if not event.GetData() then return
  m.qrModal.visible = false
  m.btnActivate.setFocus(true)
end sub

' --------------------------------------------------------------- exemplos

sub onDemo(event as Object)
  if not event.GetData() then return
  m.demoMode = true
  playDemo(0)
end sub

function playDemo(index as Integer) as Boolean
  items = demoItems()
  if index < 0 or index >= items.Count() then return false
  m.demoIndex = index
  item = items[index]
  openPlayer(StrValue(item.directUrl), StrValue(item.name), false)
  return true
end function

sub updateDemoNav()
  items = demoItems()
  m.btnPrev.visible = m.demoMode
  m.btnNext.visible = m.demoMode
  m.btnPrev.text = m.ui.previousLabel
  m.btnNext.text = m.ui.nextLabel
end sub

' ----------------------------------------------------------------- player

sub openPlayer(url as String, title as String, isLive as Boolean)
  m.currentUrl = url
  m.currentTitle = title
  m.isLive = isLive
  m.started = false
  m.activateScreen.visible = false
  m.qrModal.visible = false
  m.playerScreen.visible = true
  m.errorBox.visible = false
  m.loading.visible = false
  m.overlay.visible = false
  m.progressFill.width = 0
  m.timeNow.text = "00:00"
  m.timeEnd.text = "--:--"
  m.playerTitle.text = title

  content = CreateObject("roSGNode", "ContentNode")
  content.url = url
  content.title = title
  if Instr(1, LCase(url), ".m3u8") > 0 then
    content.streamformat = "hls"
  else
    content.streamformat = "mp4"
  end if
  m.video.content = content
  m.video.control = "play"

  m.loadTimer.control = "start"
  m.btnPlay.text = m.ui.pauseLabel
  updateDemoNav()
  m.btnPlay.setFocus(true)
end sub

sub showOverlay()
  m.overlay.visible = true
  m.btnPlay.text = m.ui.playLabel : if m.video.state = "playing" then m.btnPlay.text = m.ui.pauseLabel
  m.hideTimer.control = "start"
end sub

sub showError(message as String)
  m.loadTimer.control = "stop"
  m.hideTimer.control = "stop"
  m.loading.visible = false
  m.overlay.visible = false
  m.errorSub.text = message
  m.errorBox.visible = true
  m.btnRetry.setFocus(true)
end sub

sub onVideoState(event as Object)
  state = LCase(StrValue(event.GetData()))
  if state = "playing" then
    m.started = true
    m.loadTimer.control = "stop"
    m.loading.visible = false
    m.errorBox.visible = false
    showOverlay()
  else if state = "buffering" or state = "pending" then
    if not m.started then m.loading.visible = true
  else if state = "error" or state = "errored" then
    showError(m.ui.errorSub)
  else if state = "finished" then
    if m.demoMode then
      if not playDemo(m.demoIndex + 1) then showOverlay()
    else
      showOverlay()
    end if
  end if
end sub

sub onVideoTime(event as Object)
  if m.isLive then return
  t = m.video.time
  d = m.video.duration
  m.timeNow.text = fmtTime(t)
  if d > 0 then
    m.timeEnd.text = fmtTime(d)
    pct = Int((t / d) * 1600)
    if pct < 0 then pct = 0
    if pct > 1600 then pct = 1600
    m.progressFill.width = pct
  else
    m.timeEnd.text = "--:--"
    m.progressFill.width = 0
  end if
end sub

sub onLoadTimer(event as Object)
  if not event.GetData() then return
  if not m.started and m.video.state <> "playing" then m.loading.visible = true
end sub

sub onHideTimer(event as Object)
  if not event.GetData() then return
  if m.video.state = "playing" then m.overlay.visible = false
end sub

sub onPlay(event as Object)
  if not event.GetData() then return
  if m.video.state = "playing" then
    m.video.control = "pause"
    m.btnPlay.text = m.ui.playLabel
    m.overlay.visible = true
  else
    m.video.control = "play"
    m.btnPlay.text = m.ui.pauseLabel
    m.hideTimer.control = "start"
  end if
end sub

sub onPrev(event as Object)
  if not event.GetData() then return
  playDemo(m.demoIndex - 1)
end sub

sub onNext(event as Object)
  if not event.GetData() then return
  playDemo(m.demoIndex + 1)
end sub

sub onRetry(event as Object)
  if not event.GetData() then return
  if m.currentUrl = "" then return
  openPlayer(m.currentUrl, m.currentTitle, m.isLive)
end sub

function closePlayer() as Boolean
  m.video.control = "stop"
  m.loadTimer.control = "stop"
  m.hideTimer.control = "stop"
  m.loading.visible = false
  m.errorBox.visible = false
  m.overlay.visible = false
  m.playerScreen.visible = false
  m.demoMode = false
  m.demoIndex = -1
  showActivate()
  return true
end function

' ------------------------------------------------------------ deep link

function handleDeepLink(args as Object) as Boolean
  contentId = LCase(StrValue(args.contentid))
  mediaType = LCase(StrValue(args.mediatype))
  if contentId = "" or mediaType = "" then return false

  valid = false
  for each kind in ["movie", "episode", "series", "shortformvideo", "tvspecial", "livefeed"]
    if mediaType = kind then valid = true
  end for
  if not valid then return false

  items = demoItems()
  for i = 0 to items.Count() - 1
    if LCase(StrValue(items[i].id)) = contentId then
      storeAcceptTerms()
      m.demoMode = true
      playDemo(i)
      return true
    end if
  end for
  return false
end function

sub onDeepLink(event as Object)
  args = event.GetData()
  if args = invalid then return
  handleDeepLink(args)
end sub

' --------------------------------------------------------------- controle

function onKeyEvent(key as String, press as Boolean) as Boolean
  if not press then return false

  if key = "back" then
    if m.qrModal.visible then
      m.qrModal.visible = false
      m.btnActivate.setFocus(true)
      return true
    end if
    if m.playerScreen.visible then return closePlayer()
    if m.activateScreen.visible then
      m.global.exitApp = true
      return true
    end if
  end if

  if key = "instantreplay" and m.playerScreen.visible and not m.isLive then
    target = m.video.time - 15
    if target < 0 then target = 0
    m.video.seek = target
    showOverlay()
    return true
  end if

  return false
end function
