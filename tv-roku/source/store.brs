' Persistencia local no registry do canal Roku.
' Sem JSON: o registry guarda texto e o ParseJson so pode rodar em Task.

function regSection() as Object
  return CreateObject("roRegistrySection", "raptor")
end function

function regExists(key as String) as Boolean
  sec = regSection()
  if sec = invalid then return false
  return sec.Exists(key)
end function

function regRead(key as String) as String
  sec = regSection()
  if sec = invalid then return ""
  if not sec.Exists(key) then return ""
  value = sec.Read(key)
  if value = invalid then return ""
  return value
end function

sub regWrite(key as String, value as String)
  sec = regSection()
  if sec = invalid then return
  sec.Write(key, value)
  sec.Flush()
end sub

sub regDelete(key as String)
  sec = regSection()
  if sec = invalid then return
  if sec.Exists(key) then
    sec.Delete(key)
    sec.Flush()
  end if
end sub

function storeGet(key as String, fallback as String) as String
  value = regRead("r." + key)
  if value = "" then return fallback
  return value
end function

sub storeSet(key as String, value as String)
  regWrite("r." + key, value)
end sub

function storeGetInt(key as String, fallback as Integer) as Integer
  value = regRead("r." + key)
  if value = "" then return fallback
  return Int(Val(value))
end function

' --------------------------------------------------------------- termos

function storeTermsAccepted() as Boolean
  return storeGetInt("terms", 0) >= 2
end function

sub storeAcceptTerms()
  storeSet("terms", "2")
end sub

' --------------------------------------------------------------- sessao

function storeGetSession() as Object
  return sessionFromText(regRead("r.session"))
end function

sub storeSetSession(session as Object)
  if session = invalid then
    regDelete("r.session")
    return
  end if
  regWrite("r.session", sessionToText(session))
end sub

sub storeClearSession()
  regDelete("r.session")
end sub

function sessionToText(session as Object) as String
  fields = []
  fields.Push(cleanField(session.mode))
  fields.Push(cleanField(session.baseUrl))
  fields.Push(cleanField(session.username))
  fields.Push(cleanField(session.password))
  fields.Push(cleanField(session.m3uUrl))
  fields.Push(cleanField(session.label))
  return JoinStrings(fields, Chr(9))
end function

function sessionFromText(text as String) as Object
  if text = "" then return invalid
  parts = Split(text, Chr(9))
  if parts.Count() < 6 then return invalid
  mode = parts[0]
  if mode <> "XTREAM" and mode <> "M3U" then return invalid
  return {
    mode: mode,
    baseUrl: parts[1],
    username: parts[2],
    password: parts[3],
    m3uUrl: parts[4],
    label: parts[5]
  }
end function

' ---------------------------------------------------------- listas salvas

function storeGetLists() as Object
  text = regRead("r.lists")
  if text = "" then return []
  out = []
  lines = Split(text, Chr(10))
  for each line in lines
    s = sessionFromText(line)
    if s <> invalid then out.Push(s)
    if out.Count() >= 8 then exit for
  end for
  return out
end function

sub storeSaveList(session as Object)
  if session = invalid then return
  key = sessionKey(session)
  old = storeGetLists()
  nextList = []
  nextList.Push(session)
  for each item in old
    if sessionKey(item) <> key and nextList.Count() < 8 then
      nextList.Push(item)
    end if
  end for
  lines = []
  for each item in nextList
    lines.Push(sessionToText(item))
  end for
  regWrite("r.lists", JoinStrings(lines, Chr(10)))
end sub

sub storeRemoveList(session as Object)
  if session = invalid then return
  key = sessionKey(session)
  old = storeGetLists()
  keep = []
  for each item in old
    if sessionKey(item) <> key then keep.Push(item)
  end for
  lines = []
  for each item in keep
    lines.Push(sessionToText(item))
  end for
  regWrite("r.lists", JoinStrings(lines, Chr(10)))
end sub

' --------------------------------------------------- favoritos e recentes

function entryToText(entry as Object) as String
  fields = []
  fields.Push(cleanField(entry.id))
  fields.Push(cleanField(entry.name))
  fields.Push(cleanField(entry.logo))
  fields.Push(cleanField(entry.kind))
  fields.Push(cleanField(entry.category))
  return JoinStrings(fields, Chr(9))
end function

function entryFromText(line as String) as Object
  if line = "" then return invalid
  parts = Split(line, Chr(9))
  if parts.Count() < 4 then return invalid
  category = ""
  if parts.Count() > 4 then category = parts[4]
  return {
    id: parts[0],
    name: parts[1],
    logo: parts[2],
    kind: parts[3],
    category: category,
    rating: invalid,
    directUrl: invalid,
    containerExtension: invalid
  }
end function

function readEntries(key as String, limit as Integer) as Object
  text = regRead("r." + key)
  if text = "" then return []
  out = []
  lines = Split(text, Chr(10))
  for each line in lines
    e = entryFromText(line)
    if e <> invalid then out.Push(e)
    if out.Count() >= limit then exit for
  end for
  return out
end function

sub writeEntries(key as String, list as Object)
  lines = []
  if list <> invalid then
    for each e in list
      lines.Push(entryToText(e))
    end for
  end if
  regWrite("r." + key, JoinStrings(lines, Chr(10)))
end sub

function storeFavorites() as Object
  return readEntries("favorites", 80)
end function

function storeIsFavorite(entry as Object) as Boolean
  if entry = invalid then return false
  key = entryKey(entry)
  for each e in storeFavorites()
    if entryKey(e) = key then return true
  end for
  return false
end function

function storeToggleFavorite(entry as Object) as Boolean
  if entry = invalid then return false
  key = entryKey(entry)
  old = storeFavorites()
  nextList = []
  found = false
  for each e in old
    if entryKey(e) = key then
      found = true
    else
      nextList.Push(e)
    end if
  end for
  if not found then
    withNew = []
    withNew.Push(compactEntry(entry))
    for each e in nextList
      if withNew.Count() < 80 then withNew.Push(e)
    end for
    nextList = withNew
  end if
  writeEntries("favorites", nextList)
  return not found
end function

sub storeClearFavorites()
  writeEntries("favorites", [])
end sub

function storeRecents() as Object
  return readEntries("recents", 40)
end function

sub storeAddRecent(entry as Object)
  if entry = invalid then return
  key = entryKey(entry)
  old = storeRecents()
  nextList = []
  nextList.Push(compactEntry(entry))
  for each e in old
    if entryKey(e) <> key and nextList.Count() < 40 then nextList.Push(e)
  end for
  writeEntries("recents", nextList)
end sub

sub storeClearRecents()
  writeEntries("recents", [])
end sub

' ------------------------------------------------------------- ordenacao

function storeSortMode() as String
  if storeGet("sort", "az") = "server" then return "server"
  return "az"
end function

sub storeSetSortMode(mode as String)
  if mode = "server" then
    storeSet("sort", "server")
  else
    storeSet("sort", "az")
  end if
end sub

' ----------------------------------------------------------------- codigo

function storeCachedCode() as String
  return storeGet("deviceCode", "")
end function

sub storeCacheCode(code as String)
  storeSet("deviceCode", code)
end sub

' --------------------------------------------------------------- retomada

function storeGetResume(key as String) as Integer
  if key = "" then return 0
  value = regRead("r.res_" + key)
  if value = "" then return 0
  return Int(Val(value))
end function

sub storeSaveResume(key as String, seconds as Integer)
  if key = "" or seconds < 5 then return
  regWrite("r.res_" + key, StrI(seconds))
end sub

sub storeClearResume(key as String)
  if key <> "" then regDelete("r.res_" + key)
end sub
