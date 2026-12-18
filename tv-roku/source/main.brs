sub Main(args as Dynamic)
  screen = CreateObject("roSGScreen")
  m.port = CreateObject("roMessagePort")
  screen.SetMessagePort(m.port)

  m.global = screen.GetGlobalNode()
  m.global.AddFields({ exitApp: false })

  scene = screen.CreateScene("MainScene")
  if args <> invalid then scene.deepLink = args
  screen.Show()

  while true
    if m.global.exitApp = true then return

    msg = wait(100, m.port)

    if m.global.exitApp = true then return
    if msg <> invalid then
      if type(msg) = "roSGScreenEvent" then
        if msg.IsScreenClosed() then return
      else if type(msg) = "roInputEvent" then
        if msg.IsInput() then
          info = msg.GetInfo()
          if info.DoesExist("contentid") and info.DoesExist("mediatype") then
            scene.deepLink = info
          end if
        end if
      end if
    end if
  end while
end sub
