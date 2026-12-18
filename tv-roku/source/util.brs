' Utilidades gerais do Raptor Player (Roku).
' Este arquivo e incluido pelos componentes e pelas Tasks.

function appLanguage() as String
  di = CreateObject("roDeviceInfo")
  if di <> invalid then
    loc = LCase(StrValue(di.GetCurrentLocale()))
    if Left(loc, 2) = "pt" then return "pt"
  end if
  return "en"
end function

function isEnglishApp() as Boolean
  return appLanguage() = "en"
end function

function fold(value as Dynamic) as String
  s = LCase(StrValue(value))
  accents = [
    [225, "a"], [224, "a"], [226, "a"], [227, "a"], [228, "a"],
    [233, "e"], [232, "e"], [234, "e"], [235, "e"],
    [237, "i"], [236, "i"], [238, "i"], [239, "i"],
    [243, "o"], [242, "o"], [244, "o"], [245, "o"], [246, "o"],
    [250, "u"], [249, "u"], [251, "u"], [252, "u"],
    [231, "c"], [241, "n"],
    [193, "a"], [192, "a"], [194, "a"], [195, "a"], [196, "a"],
    [201, "e"], [200, "e"], [202, "e"], [203, "e"],
    [205, "i"], [204, "i"], [206, "i"], [207, "i"],
    [211, "o"], [210, "o"], [212, "o"], [213, "o"], [214, "o"],
    [218, "u"], [217, "u"], [219, "u"], [220, "u"],
    [199, "c"], [209, "n"]
  ]
  for each pair in accents
    s = s.Replace(Chr(pair[0]), pair[1])
  end for

  out = ""
  prevSpace = true
  for i = 0 to Len(s) - 1
    code = Asc(s.Mid(i, 1))
    isDigit = (code >= 48 and code <= 57)
    isLetter = (code >= 97 and code <= 122)
    if isDigit or isLetter then
      out = out + Chr(code)
      prevSpace = false
    else if not prevSpace then
      out = out + " "
      prevSpace = true
    end if
  end for
  return out.Trim()
end function

function StrValue(value as Dynamic) as String
  if value = invalid then return ""
  t = Type(value)
  if t = "String" or t = "roString" then return value
  if t = "Integer" or t = "LongInteger" or t = "Float" or t = "Double" then return StrI(Int(value))
  return ""
end function

function normalizeCode(value as Dynamic) as String
  s = UCase(StrValue(value))
  out = ""
  for i = 0 to Len(s) - 1
    c = s.Mid(i, 1)
    code = Asc(c)
    if (code >= 48 and code <= 57) or (code >= 65 and code <= 90) then
      out = out + c
    end if
  end for
  return out
end function

function formatMac(value as Dynamic) as String
  clean = normalizeCode(value)
  if Len(clean) > 12 then clean = clean.Mid(0, 12)
  parts = []
  i = 0
  while i < Len(clean)
    parts.Push(clean.Mid(i, 2))
    i = i + 2
  end while
  return JoinStrings(parts, ":")
end function

function JoinStrings(list as Object, sep as String) as String
  out = ""
  if list = invalid then return out
  for i = 0 to list.Count() - 1
    if i > 0 then out = out + sep
    out = out + StrValue(list[i])
  end for
  return out
end function

function endsWith(text as String, suffix as String) as Boolean
  if Len(suffix) > Len(text) then return false
  return LCase(text.Mid(Len(text) - Len(suffix), Len(suffix))) = LCase(suffix)
end function

function normalizeBase(raw as Dynamic) as String
  base = StrValue(raw).Trim()
  if base = "" then return ""
  if not (LCase(base.Mid(0, 7)) = "http://" or LCase(base.Mid(0, 8)) = "https://") then
    base = "http://" + base
  end if

  q = Instr(1, base, "?")
  if q > 0 then base = base.Mid(0, q - 1)
  h = Instr(1, base, "#")
  if h > 0 then base = base.Mid(0, h - 1)

  while Len(base) > 0 and base.Mid(Len(base) - 1, 1) = "/"
    base = base.Mid(0, Len(base) - 1)
  end while

  suffixes = ["/player_api.php", "/get.php", "/panel_api.php", "/xmltv.php"]
  for each suffix in suffixes
    if endsWith(base, suffix) then
      base = base.Mid(0, Len(base) - Len(suffix))
      while Len(base) > 0 and base.Mid(Len(base) - 1, 1) = "/"
        base = base.Mid(0, Len(base) - 1)
      end while
      exit for
    end if
  end for
  return base
end function

function normalizeRemoteUrl(raw as Dynamic) as String
  text = StrValue(raw).Trim()
  if text = "" then return ""
  lower = LCase(text)
  if lower.Mid(0, 7) = "http://" or lower.Mid(0, 8) = "https://" or lower.Mid(0, 7) = "file://" then
    return text
  end if
  return "http://" + text
end function

function xtreamFromM3uUrl(raw as Dynamic) as Object
  text = StrValue(raw).Trim()
  if Instr(1, LCase(text), "get.php") = 0 then return invalid
  q = Instr(1, text, "?")
  if q = 0 then return invalid

  query = text.Mid(q, Len(text) - q)
  parts = Split(query, "&")
  user = ""
  pass = ""
  for each part in parts
    eq = Instr(1, part, "=")
    if eq = 0 then continue for
    key = LCase(part.Mid(0, eq - 1))
    value = part.Mid(eq, Len(part) - eq)
    if key = "username" or key = "user" then user = value
    if key = "password" or key = "pass" then pass = value
  end for
  if user = "" or pass = "" then return invalid

  base = text.Mid(0, q - 1)
  if endsWith(base, "/get.php") then base = base.Mid(0, Len(base) - 8)
  while Len(base) > 0 and base.Mid(Len(base) - 1, 1) = "/"
    base = base.Mid(0, Len(base) - 1)
  end while
  if base = "" then return invalid

  return {
    mode: "XTREAM",
    baseUrl: base,
    username: user,
    password: pass,
    m3uUrl: "",
    label: ""
  }
end function

function sessionKey(session as Object) as String
  if session = invalid then return ""
  mode = StrValue(session.mode)
  if mode = "M3U" then
    return mode + "|" + StrValue(session.m3uUrl) + "|" + StrValue(session.username)
  end if
  return mode + "|" + StrValue(session.baseUrl) + "|" + StrValue(session.username)
end function

function sessionName(session as Object) as String
  if session = invalid then return ""
  label = StrValue(session.label)
  if label <> "" then return label
  if StrValue(session.mode) = "M3U" then
    url = StrValue(session.m3uUrl)
    q = Instr(1, url, "?")
    if q > 0 then url = url.Mid(0, q - 1)
    parts = Split(url, "/")
    if parts.Count() > 0 then return parts[parts.Count() - 1]
    return "Lista M3U"
  end if
  return normalizeBase(session.baseUrl)
end function

function entryKey(entry as Object) as String
  if entry = invalid then return ""
  id = entry.id
  if id = invalid then id = entry.name
  return StrValue(entry.kind) + "|" + StrValue(id)
end function

function compactEntry(entry as Object) as Object
  if entry = invalid then return invalid
  return {
    id: entry.id,
    name: StrValue(entry.name),
    logo: StrValue(entry.logo),
    kind: StrValue(entry.kind),
    category: StrValue(entry.category)
  }
end function

function cleanField(value as Dynamic) as String
  s = StrValue(value)
  s = s.Replace(Chr(9), " ")
  s = s.Replace(Chr(10), " ")
  s = s.Replace(Chr(13), " ")
  return s
end function

function tokenIsNumber(token as String) as Boolean
  if Len(token) = 0 then return false
  for i = 0 to Len(token) - 1
    code = Asc(token.Mid(i, 1))
    if code < 48 or code > 57 then return false
  end for
  return true
end function

function compareNameStrings(a as String, b as String) as Integer
  ka = fold(a)
  kb = fold(b)
  if ka = "" and kb = "" then return 0
  if ka = "" then return 1
  if kb = "" then return -1

  pa = Split(ka, " ")
  pb = Split(kb, " ")
  n = pa.Count()
  if pb.Count() < n then n = pb.Count()

  for i = 0 to n - 1
    xa = pa[i]
    xb = pb[i]
    if xa = xb then continue for
    na = tokenIsNumber(xa)
    nb = tokenIsNumber(xb)
    if na and nb then
      da = Int(Val(xa))
      db = Int(Val(xb))
      if da < db then return -1
      if da > db then return 1
    else if na then
      return -1
    else if nb then
      return 1
    end if
    if xa < xb then return -1
    return 1
  end for
  if pa.Count() < pb.Count() then return -1
  if pa.Count() > pb.Count() then return 1
  return 0
end function

function compareEntries(a as Object, b as Object) as Integer
  an = ""
  bn = ""
  if a <> invalid then an = StrValue(a.name)
  if b <> invalid then bn = StrValue(b.name)
  return compareNameStrings(an, bn)
end function

function mergeEntries(a as Object, b as Object) as Object
  out = []
  i = 0
  j = 0
  while i < a.Count() and j < b.Count()
    if compareEntries(a[i], b[j]) <= 0 then
      out.Push(a[i])
      i = i + 1
    else
      out.Push(b[j])
      j = j + 1
    end if
  end while
  while i < a.Count()
    out.Push(a[i])
    i = i + 1
  end while
  while j < b.Count()
    out.Push(b[j])
    j = j + 1
  end while
  return out
end function

function sortByName(list as Object) as Object
  if list = invalid then return []
  n = list.Count()
  if n < 2 then return list
  mid = Int(n / 2)
  left = []
  right = []
  for i = 0 to mid - 1
    left.Push(list[i])
  end for
  for i = mid to n - 1
    right.Push(list[i])
  end for
  return mergeEntries(sortByName(left), sortByName(right))
end function

function containsFold(haystack as String, needle as String) as Boolean
  if fold(needle) = "" then return true
  return Instr(1, fold(haystack), fold(needle)) > 0
end function

function fmtTime(seconds as Dynamic) as String
  total = Int(Val(StrValue(seconds)))
  if total < 0 then total = 0
  h = Int(total / 3600)
  m = Int((total - (h * 3600)) / 60)
  s = total - (h * 3600) - (m * 60)
  mm = StrI(m)
  if m < 10 then mm = "0" + mm
  ss = StrI(s)
  if s < 10 then ss = "0" + ss
  if h > 0 then return StrI(h) + ":" + mm + ":" + ss
  return mm + ":" + ss
end function

function demoItems() as Object
  if isEnglishApp() then
    return [
      { id: "demo-1", name: "Sample 1 - Sintel (720p)", kind: "VOD", logo: "", category: "Samples", directUrl: "https://github.com/sempapixver-rgb/raptor-player/releases/download/demo-media/demo-1.mp4", containerExtension: "mp4" },
      { id: "demo-2", name: "Sample 2 - Big Buck Bunny", kind: "VOD", logo: "", category: "Samples", directUrl: "https://github.com/sempapixver-rgb/raptor-player/releases/download/demo-media/demo-2.mp4", containerExtension: "mp4" },
      { id: "demo-3", name: "Sample 3 - Sintel (trailer)", kind: "VOD", logo: "", category: "Samples", directUrl: "https://github.com/sempapixver-rgb/raptor-player/releases/download/demo-media/demo-3.mp4", containerExtension: "mp4" },
      { id: "demo-4", name: "Sample 4 - Jellyfish (720p)", kind: "VOD", logo: "", category: "Samples", directUrl: "https://github.com/sempapixver-rgb/raptor-player/releases/download/demo-media/demo-4.mp4", containerExtension: "mp4" }
    ]
  end if
  return [
    { id: "demo-1", name: "Exemplo 1 - Sintel (720p)", kind: "VOD", logo: "", category: "Exemplos", directUrl: "https://github.com/sempapixver-rgb/raptor-player/releases/download/demo-media/demo-1.mp4", containerExtension: "mp4" },
    { id: "demo-2", name: "Exemplo 2 - Big Buck Bunny", kind: "VOD", logo: "", category: "Exemplos", directUrl: "https://github.com/sempapixver-rgb/raptor-player/releases/download/demo-media/demo-2.mp4", containerExtension: "mp4" },
    { id: "demo-3", name: "Exemplo 3 - Sintel (trailer)", kind: "VOD", logo: "", category: "Exemplos", directUrl: "https://github.com/sempapixver-rgb/raptor-player/releases/download/demo-media/demo-3.mp4", containerExtension: "mp4" },
    { id: "demo-4", name: "Exemplo 4 - Aguas-vivas (720p)", kind: "VOD", logo: "", category: "Exemplos", directUrl: "https://github.com/sempapixver-rgb/raptor-player/releases/download/demo-media/demo-4.mp4", containerExtension: "mp4" }
  ]
end function

function siteLinkFor(code as Dynamic) as String
  return "https://raptor-player.netlify.app/?code=" + normalizeCode(code)
end function

function deviceCode() as String
  cached = storeCachedCode()
  if cached <> "" then return cached

  di = CreateObject("roDeviceInfo")
  model = "Roku"
  seed = ""
  if di <> invalid then
    model = di.GetModelDisplayName()
    seed = di.GetChannelClientId()
    if seed = invalid then seed = ""
  end if
  if Len(seed) < 8 then
    seed = storeGet("deviceSeed", "")
    if seed = "" then
      seed = "roku-" + model + "-" + StrI(CreateObject("roDateTime").AsSeconds())
      storeSet("deviceSeed", seed)
    end if
  end if

  digest = CreateObject("roEVPDigest")
  digest.Setup("sha256")
  hex = digest.Process(seed + "|raptor|" + model)
  if Type(hex) <> "String" or Len(hex) < 12 then
    hex = "A1B2C3D4E5F60718293A4B5C6D7E8F90"
  end if

  parts = []
  for i = 0 to 5
    parts.Push(UCase(hex.Mid(i * 2, 2)))
  end for
  code = JoinStrings(parts, ":")
  storeCacheCode(code)
  return code
end function

function clockText() as String
  dt = CreateObject("roDateTime")
  h = StrI(dt.GetHours())
  if dt.GetHours() < 10 then h = "0" + h
  m = StrI(dt.GetMinutes())
  if dt.GetMinutes() < 10 then m = "0" + m
  return h + ":" + m
end function

sub showToast(text as String)
  seq = m.global.toastSeq
  if seq = invalid then seq = 0
  seq = seq + 1
  m.global.toastSeq = seq
  m.global.toast = { text: text, seq: seq }
end sub
