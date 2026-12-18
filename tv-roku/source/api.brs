' Fontes de conteudo: Xtream Codes e listas M3U.
' Funcoes puras (sem rede); a rede fica na Task.

function isDigitChar(c as String) as Boolean
  if Len(c) = 0 then return false
  code = Asc(c)
  return code >= 48 and code <= 57
end function

function isAlphaNumChar(c as String) as Boolean
  if Len(c) = 0 then return false
  code = Asc(c)
  if code >= 48 and code <= 57 then return true
  if code >= 65 and code <= 90 then return true
  if code >= 97 and code <= 122 then return true
  return false
end function

function trimChars(text as String, chars as String) as String
  s = text
  while Len(s) > 0 and Instr(1, chars, s.Mid(0, 1)) > 0
    s = s.Mid(1, Len(s) - 1)
  end while
  while Len(s) > 0 and Instr(1, chars, s.Mid(Len(s) - 1, 1)) > 0
    s = s.Mid(0, Len(s) - 1)
  end while
  return s
end function

function splitEpisode(title as Dynamic) as Object
  text = StrValue(title).Trim()
  low = LCase(text)
  n = Len(low)
  if n < 4 then return invalid

  ' Formato S01E02
  for i = 0 to n - 4
    if low.Mid(i, 1) = "s" then
      j = i + 1
      d1 = 0
      while j < n and isDigitChar(low.Mid(j, 1)) and d1 < 2
        j = j + 1
        d1 = d1 + 1
      end while
      if d1 > 0 and j < n and low.Mid(j, 1) = "e" then
        k = j + 1
        d2 = 0
        while k < n and isDigitChar(low.Mid(k, 1)) and d2 < 3
          k = k + 1
          d2 = d2 + 1
        end while
        if d2 > 0 then
          prefixOk = (i = 0) or (not isAlphaNumChar(low.Mid(i - 1, 1)))
          suffixOk = (k >= n) or (not isDigitChar(low.Mid(k, 1)))
          if prefixOk and suffixOk then
            serie = trimChars(text.Mid(0, i), " -._:[]()|")
            if serie <> "" then
              return {
                serie: serie,
                season: Int(Val(low.Mid(i + 1, d1))),
                episode: Int(Val(low.Mid(j + 1, d2)))
              }
            end if
          end if
        end if
      end if
    end if
  end for

  ' Formato 1x02
  for i = 0 to n - 3
    if low.Mid(i, 1) = "x" then
      a = i - 1
      d1 = 0
      while a >= 0 and isDigitChar(low.Mid(a, 1)) and d1 < 2
        a = a - 1
        d1 = d1 + 1
      end while
      b = i + 1
      d2 = 0
      while b < n and isDigitChar(low.Mid(b, 1)) and d2 < 3
        b = b + 1
        d2 = d2 + 1
      end while
      if d1 > 0 and d2 > 0 then
        serie = trimChars(text.Mid(0, i - d1), " -._:[]()|")
        if serie <> "" then
          return {
            serie: serie,
            season: Int(Val(low.Mid(i - d1, d1))),
            episode: Int(Val(low.Mid(i + 1, d2)))
          }
        end if
      end if
    end if
  end for

  return invalid
end function

function stripLeadingMarker(text as String) as String
  s = text.Trim()
  low = LCase(s)
  n = Len(low)
  if n < 3 then return s

  ' S01E02 / S1E2 no comeco
  if low.Mid(0, 1) = "s" then
    j = 1
    d1 = 0
    while j < n and isDigitChar(low.Mid(j, 1)) and d1 < 3
      j = j + 1
      d1 = d1 + 1
    end while
    if d1 > 0 and j < n and low.Mid(j, 1) = "e" then
      k = j + 1
      d2 = 0
      while k < n and isDigitChar(low.Mid(k, 1)) and d2 < 3
        k = k + 1
        d2 = d2 + 1
      end while
      if d2 > 0 then return trimChars(s.Mid(k, Len(s) - k), " -._:|")
    end if
  end if

  ' 1x02 no comeco
  i = 0
  d1 = 0
  while i < n and isDigitChar(low.Mid(i, 1)) and d1 < 3
    i = i + 1
    d1 = d1 + 1
  end while
  if d1 > 0 and i < n and low.Mid(i, 1) = "x" then
    k = i + 1
    d2 = 0
    while k < n and isDigitChar(low.Mid(k, 1)) and d2 < 3
      k = k + 1
      d2 = d2 + 1
    end while
    if d2 > 0 then return trimChars(s.Mid(k, Len(s) - k), " -._:|")
  end if

  return s
end function

function episodeTitle(full as Dynamic, serie as String, season as Integer, number as Integer) as String
  text = StrValue(full)
  if serie <> "" and Instr(1, text, serie) = 1 then
    text = text.Mid(Len(serie), Len(text) - Len(serie))
  end if
  text = trimChars(text, " -._:|")
  text = stripLeadingMarker(text)
  text = trimChars(text, " -._:|")
  if text = "" then return "T" + StrI(season) + " E" + StrI(number)
  return text
end function

function isLiveCategory(group as String) as Boolean
  g = fold(group)
  if g = "" then return false

  movieAndSeries = ["filmes e series", "filmes series", "filmes serie", "series e filmes", "series filmes", "filmes & series", "series & filmes"]
  for each term in movieAndSeries
    if Instr(1, g, term) > 0 then return true
  end for

  if g = "filme" or g = "filmes" or Instr(1, g, "filme ") = 1 or Instr(1, g, "filmes ") = 1 then
    return false
  end if

  liveWords = ["canais", "canal ", "ao vivo", "futebol", "esporte", "noticia", "infantil", "documentario", "variedade", "aberta", "assinatura", "ppv", "adulto", "jogos brasileirao", "brasileirao", "campeonato", "copa", "nba", "nfl", "ufc", "luta", "combate", "premiere", "radio", "24h", "24 horas", "live"]
  for each term in liveWords
    if Instr(1, g, term) > 0 then return true
  end for
  return false
end function

function classifyM3uUrl(url as String, group as String, title as String) as String
  u = LCase(url)
  g = fold(group)
  if isLiveCategory(g) then return "LIVE"
  if Instr(1, u, "/series/") > 0 then return "SERIES"
  if Instr(1, u, "/movie/") > 0 then return "VOD"
  if Instr(1, u, "/live/") > 0 then return "LIVE"
  if splitEpisode(title) <> invalid then return "SERIES"

  seriesWords = ["serie", "temporada", "novela", "anime", "dorama", "shows", "show "]
  for each term in seriesWords
    if Instr(1, g, term) > 0 then return "SERIES"
  end for

  vodWords = ["filme", "movie", "vod", "cinema", "lancamento", "trailer"]
  for each term in vodWords
    if Instr(1, g, term) > 0 then return "VOD"
  end for

  liveWords = ["ao vivo", "live", "noticia", "infantil", "documentario"]
  for each term in liveWords
    if Instr(1, g, term) > 0 then return "LIVE"
  end for

  clean = u
  q = Instr(1, clean, "?")
  if q > 0 then clean = clean.Mid(0, q - 1)
  extensions = [".mp4", ".mkv", ".avi", ".mov", ".webm"]
  for each ext in extensions
    if endsWith(clean, ext) then return "VOD"
  end for
  return "LIVE"
end function

function attrValue(line as String, key as String) as String
  low = LCase(line)
  pos = Instr(1, low, LCase(key) + "=")
  if pos = 0 then return ""
  start = pos + Len(key)
  if low.Mid(start, 1) = Chr(34) then start = start + 1
  finish = Instr(start + 1, line, Chr(34))
  if finish = 0 then return ""
  return line.Mid(start, finish - start - 1)
end function

function parseM3u(text as String) as Object
  out = []
  name = ""
  logo = ""
  group = ""
  lines = Split(text, Chr(10))
  for each rawLine in lines
    line = rawLine.Trim()
    if line = "" then continue for

    if LCase(line.Mid(0, 7)) = "#extinf" then
      logo = attrValue(line, "tvg-logo")
      group = attrValue(line, "group-title")
      if group = "" then group = attrValue(line, "tvg-group")
      lastComma = 0
      for i = 0 to Len(line) - 1
        if line.Mid(i, 1) = "," then lastComma = i
      end for
      name = line.Mid(lastComma + 1, Len(line) - lastComma - 1).Trim()
      if name = "" then name = "Sem titulo"
      continue for
    end if

    if LCase(line.Mid(0, 8)) = "#extgrp:" then
      group = line.Mid(8, Len(line) - 8).Trim()
      continue for
    end if

    if line.Mid(0, 1) = "#" then continue for

    if name <> "" then
      item = {
        id: "m3u-" + StrI(out.Count()),
        name: name,
        logo: logo,
        categoryId: group,
        kind: classifyM3uUrl(line, group, name),
        containerExtension: "",
        rating: invalid,
        plot: invalid,
        year: invalid,
        directUrl: line
      }
      out.Push(item)
      if out.Count() >= 60000 then exit for
      name = ""
      logo = ""
      group = ""
    end if
  end for
  return out
end function

function hashKey(value as String) as String
  hash = 5381
  for i = 0 to Len(value) - 1
    hash = ((hash * 33) + Asc(value.Mid(i, 1))) MOD 2147483647
  end for
  return StrI(hash)
end function

function sortEpisodesByNumber(list as Object) as Object
  n = list.Count()
  if n < 2 then return list
  for i = 1 to n - 1
    item = list[i]
    j = i - 1
    while j >= 0
      other = list[j]
      if other.number > item.number then
        list[j + 1] = other
        j = j - 1
      else if other.number = item.number and compareNameStrings(other.title, item.title) > 0 then
        list[j + 1] = other
        j = j - 1
      else
        exit while
      end if
    end while
    list[j + 1] = item
  end for
  return list
end function

function buildSeriesM3u(entries as Object) as Object
  buckets = {}
  order = []
  looseBySerie = {}

  for each entry in entries
    if entry.kind <> "SERIES" then continue for
    parts = splitEpisode(entry.name)
    if parts = invalid then
      serieName = StrValue(entry.name).Trim()
      loose = looseBySerie[serieName]
      if loose = invalid then loose = 0
      loose = loose + 1
      looseBySerie[serieName] = loose
      parts = { serie: serieName, season: 1, episode: loose }
    end if

    key = fold(parts.serie)
    if key = "" then continue for
    bucket = buckets[key]
    if bucket = invalid then
      bucket = {
        title: parts.serie,
        cover: "",
        genres: [],
        episodes: [],
        seen: {},
        count: 0
      }
      buckets[key] = bucket
      order.Push(key)
    end if

    if bucket.cover = "" and StrValue(entry.logo) <> "" then bucket.cover = entry.logo
    category = StrValue(entry.categoryId)
    if category <> "" then
      found = false
      for each g in bucket.genres
        if g = category then found = true
      end for
      if not found then bucket.genres.Push(category)
    end if

    number = parts.episode
    if number <= 0 then number = bucket.count + 1
    title = episodeTitle(entry.name, parts.serie, parts.season, number)
    dedupe = StrValue(entry.directUrl)
    if dedupe = "" then dedupe = "s" + StrI(parts.season) + "e" + StrI(number) + "-" + LCase(title)

    if bucket.seen[dedupe] = invalid then
      bucket.seen[dedupe] = true
      bucket.count = bucket.count + 1
      bucket.episodes.Push({
        id: entry.id,
        title: title,
        season: parts.season,
        number: number,
        url: StrValue(entry.directUrl),
        ext: "",
        plot: invalid,
        duration: invalid,
        logo: StrValue(entry.logo)
      })
    end if
  end for

  seriesMap = {}
  for each key in order
    bucket = buckets[key]
    bySeason = {}
    seasonOrder = []
    for each ep in bucket.episodes
      s = StrI(ep.season)
      list = bySeason[s]
      if list = invalid then
        list = []
        bySeason[s] = list
        seasonOrder.Push(ep.season)
      end if
      list.Push(ep)
    end for

    seasons = []
    for each seasonNumber in seasonOrder
      eps = bySeason[StrI(seasonNumber)]
      if eps <> invalid and eps.Count() > 0 then
        seasons.Push({ number: seasonNumber, episodes: sortEpisodesByNumber(eps) })
      end if
    end for

    ' Ordena temporadas.
    n = seasons.Count()
    for i = 1 to n - 1
      item = seasons[i]
      j = i - 1
      while j >= 0
        if seasons[j].number > item.number then
          seasons[j + 1] = seasons[j]
          j = j - 1
        else
          exit while
        end if
      end while
      seasons[j + 1] = item
    end for

    id = "s-" + hashKey(key)
    genre = ""
    if bucket.genres.Count() > 0 then genre = bucket.genres[0]
    seriesMap[id] = {
      id: id,
      name: bucket.title,
      cover: bucket.cover,
      plot: "",
      cast: "",
      genre: genre,
      genres: bucket.genres,
      releaseDate: "",
      rating: invalid,
      seasons: seasons
    }
  end for
  return seriesMap
end function

function m3uCategories(items as Object, kind as String, seriesMap as Object) as Object
  out = []
  seen = {}
  if kind = "SERIES" then
    if seriesMap <> invalid then
      for each id in seriesMap.Keys()
        detail = seriesMap[id]
        for each g in detail.genres
          if g <> "" and seen[g] = invalid then
            seen[g] = true
            out.Push({ id: g, name: g })
          end if
        end for
      end for
    end if
  else
    for each item in items
      if item.kind <> kind then continue for
      cat = StrValue(item.categoryId)
      if cat <> "" and seen[cat] = invalid then
        seen[cat] = true
        out.Push({ id: cat, name: cat })
      end if
    end for
  end if
  return sortByName(out)
end function

function m3uItems(items as Object, kind as String, categoryId as String, seriesMap as Object) as Object
  if kind = "SERIES" then
    out = []
    if seriesMap = invalid then return out
    for each id in seriesMap.Keys()
      detail = seriesMap[id]
      if categoryId <> "" then
        found = false
        for each g in detail.genres
          if g = categoryId then found = true
        end for
        if not found then continue for
      end if
      genre = ""
      if detail.genres.Count() > 0 then genre = detail.genres[0]
      out.Push({
        id: detail.id,
        name: detail.name,
        logo: detail.cover,
        categoryId: categoryId,
        kind: "SERIES",
        containerExtension: "",
        rating: detail.rating,
        plot: detail.plot,
        year: invalid,
        directUrl: invalid
      })
    end for
    return sortByName(out)
  end if

  out = []
  for each item in items
    if item.kind <> kind then continue for
    if categoryId <> "" and StrValue(item.categoryId) <> categoryId then continue for
    out.Push(item)
  end for
  return out
end function

function m3uSeriesInfo(seriesMap as Object, seriesId as String) as Object
  if seriesMap = invalid then return invalid
  return seriesMap[seriesId]
end function

' --------------------------------------------------------------- Xtream

function uriEncode(value as Dynamic) as String
  text = StrValue(value)
  hexChars = "0123456789ABCDEF"
  out = ""
  for i = 0 to Len(text) - 1
    c = text.Mid(i, 1)
    code = Asc(c)
    safe = (code >= 48 and code <= 57) or (code >= 65 and code <= 90) or (code >= 97 and code <= 122) or code = 45 or code = 46 or code = 95 or code = 126
    if safe then
      out = out + c
    else
      out = out + "%" + hexChars.Mid(Int(code / 16), 1) + hexChars.Mid((code MOD 16), 1)
    end if
  end for
  return out
end function

function xtreamApiUrl(session as Object, action as String, extra as Object) as String
  if session = invalid then return ""
  url = normalizeBase(session.baseUrl) + "/player_api.php?username=" + uriEncode(session.username) + "&password=" + uriEncode(session.password)
  if action <> "" then url = url + "&action=" + action
  if extra <> invalid then
    for each key in extra.Keys()
      url = url + "&" + key + "=" + uriEncode(extra[key])
    end for
  end if
  return url
end function

function xtreamPlayUrl(session as Object, entry as Object) as String
  if session = invalid or entry = invalid then return ""
  base = normalizeBase(session.baseUrl)
  user = uriEncode(session.username)
  pass = uriEncode(session.password)
  kind = StrValue(entry.kind)
  if kind = "LIVE" then
    return base + "/live/" + user + "/" + pass + "/" + StrValue(entry.id) + ".m3u8"
  end if
  if kind = "VOD" then
    ext = StrValue(entry.containerExtension)
    if ext = "" then ext = "mp4"
    return base + "/movie/" + user + "/" + pass + "/" + StrValue(entry.id) + "." + ext
  end if
  return ""
end function

function xtreamEpisodeUrl(session as Object, episode as Object) as String
  if session = invalid or episode = invalid then return ""
  base = normalizeBase(session.baseUrl)
  ext = StrValue(episode.ext)
  if ext = "" then ext = "mp4"
  return base + "/series/" + uriEncode(session.username) + "/" + uriEncode(session.password) + "/" + StrValue(episode.id) + "." + ext
end function

function playUrlFor(session as Object, entry as Object, episode as Object) as String
  if session = invalid then return ""
  if StrValue(session.mode) = "M3U" then
    if episode <> invalid then return StrValue(episode.url)
    return StrValue(entry.directUrl)
  end if
  if episode <> invalid then return xtreamEpisodeUrl(session, episode)
  return xtreamPlayUrl(session, entry)
end function

function kindLabel(kind as String) as String
  if kind = "LIVE" then return "Canais"
  if kind = "VOD" then return "Filmes"
  if kind = "SERIES" then return "Series"
  return "Conteudo"
end function

function makePlayerItem(url as String, title as String, kind as String, id as String) as Object
  return {
    url: url,
    title: title,
    kind: kind,
    id: id,
    logo: ""
  }
end function
