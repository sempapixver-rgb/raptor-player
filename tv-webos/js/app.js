/* Raptor Player — webOS. Controlador principal. */

var APP_VERSION = '1.2.6';

/* Itens por página: evita milhares de elementos na memória da TV. */
var PAGE_SIZE = 60;

/* Vídeos públicos de demonstração (CC-BY, Blender Foundation), em MP4/H.264.
   Servem para testar o player sem lista, login ou credencial. */
var DEMO_ITEMS = [
  { url: 'https://github.com/sempapixver-rgb/raptor-player/releases/download/demo-media/demo-1.mp4', title: 'Exemplo 1 · Sintel (720p)' },
  { url: 'https://github.com/sempapixver-rgb/raptor-player/releases/download/demo-media/demo-2.mp4', title: 'Exemplo 2 · Big Buck Bunny (trailer)' },
  { url: 'https://github.com/sempapixver-rgb/raptor-player/releases/download/demo-media/demo-3.mp4', title: 'Exemplo 3 · Sintel (trailer)' },
  { url: 'https://github.com/sempapixver-rgb/raptor-player/releases/download/demo-media/demo-4.mp4', title: 'Exemplo 4 · Águas-vivas (720p)' }
];

var App = {

  session: null,
  source: null,
  section: MediaKind.LIVE,
  activeCat: null,
  filter: 'all',
  catCache: {},
  itemCache: {},
  cacheOrder: [],
  lastCat: {},
  sectionToken: 0,
  page: 0,
  currentList: [],
  baseList: [],
  searchQuery: '',
  searchTimer: null,
  typing: false,
  searchIndex: {},
  searchToken: 0,
  searchLoading: false,
  detail: null,
  detailItem: null,
  infoReturn: null,

  selected: null,
  previewUrl: null,
  previewTimer: null,
  previewDebounce: null,
  synopsisDebounce: null,
  previewFailed: false,
  epgPrograms: null,
  epgToken: 0,
  epgTimer: null,

  playing: null,
  playingSeason: null,
  playingEpIndex: -1,
  demoMode: false,
  demoIndex: -1,
  vodCache: {},
  vodToken: 0,

  code: null,
  pollTimer: null,
  pollTries: 0,
  pollBusy: false,

  /* =============================================================== boot */

  init: function () {
    this.bindKeys();
    Focus.bindPointer();
    this.startClock();

    var self = this;
    $('btnAccept').addEventListener('click', function () {
      Store.acceptTerms();
      if (self.session) self.openSettings();
      else self.boot();
    });

    this.bindLogin();
    this.bindSearch();
    this.bindSettings();
    this.bindPreview();

    $('btnRefresh').addEventListener('click', function () {
      self.reloadContent();
    });

    var btnMenu = $('btnMenu');
    if (btnMenu) btnMenu.addEventListener('click', function () { self.openMenu(); });

    if (!Store.termsAccepted()) {
      Screens.show('screen-terms');
      Focus.first($('screen-terms'));
    } else {
      this.boot();
    }
  },

  boot: function () {
    var session = Store.session();
    if (session) {
      this.enterHome(session);
    } else {
      this.showLogin();
    }
  },

  startClock: function () {
    var self = this;
    function tick() {
      var now = new Date();
      var text = pad2(now.getHours()) + ':' + pad2(now.getMinutes());
      var clock = $('clock');
      if (clock) clock.textContent = text;
    }
    tick();
    setInterval(tick, 15000);
  },

  /* ============================================================ teclado */

  bindKeys: function () {
    var self = this;

    document.addEventListener('keydown', function (event) {
      var code = event.keyCode;

      if (code === 461) {
        event.preventDefault();
        self.back();
        return;
      }

      var active = document.activeElement;

      // Termos de uso: as setas rolam o texto; no fim, o foco desce para o botão.
      if (active && active.id === 'termsScroll' && (code === 38 || code === 40)) {
        event.preventDefault();
        if (code === 40) {
          if (active.scrollTop + active.clientHeight >= active.scrollHeight - 2) Focus.move('down');
          else active.scrollTop += 90;
        } else {
          if (active.scrollTop <= 0) Focus.move('up');
          else active.scrollTop -= 90;
        }
        return;
      }

      // Player com a barra escondida: a primeira tecla só mostra os controles.
      if (self.isPlayerOpen() && $('playerOverlay').classList.contains('hidden') &&
          $('playerError').classList.contains('hidden') &&
          (code === 13 || code === 37 || code === 38 || code === 39 || code === 40)) {
        event.preventDefault();
        Player.showOverlay();
        Player.scheduleHide();
        return;
      }

      // A barra de tempo só mostra o progresso. OK pausa/continua.
      if (self.isPlayerOpen() && active && active.id === 'progress') {
        if (code === 13) { event.preventDefault(); Player.toggle(); Player.scheduleHide(); return; }
      }
      if (code === 37 || code === 38 || code === 39 || code === 40) {
        var digitando = document.activeElement && document.activeElement.id === 'searchInput';
        // Com o campo de busca em foco, as setas editam o texto; só "baixo"
        // sai do campo e vai para o primeiro resultado.
        if (digitando && code === 40) {
          event.preventDefault();
          self.focusFirstResult();
          return;
        }
        if (digitando) return;
        event.preventDefault();
        Focus.move(code === 37 ? 'left' : code === 39 ? 'right' : code === 38 ? 'up' : 'down');
        return;
      }

      if (code === 13) {
        var active = document.activeElement;
        var tag = active && active.tagName ? active.tagName.toUpperCase() : '';
        if (tag === 'BUTTON' || tag === 'INPUT' || tag === 'A') return;
        if (active && active.classList && active.classList.contains('focusable')) {
          event.preventDefault();
          active.click();
        }
        return;
      }

      if (!self.isPlayerOpen()) return;

      if (code === 415) { event.preventDefault(); Player.play(); }
      else if (code === 19) { event.preventDefault(); Player.pause(); }
      else if (code === 417 || code === 412) { event.preventDefault(); }
      else if (code === 413) { event.preventDefault(); self.closePlayer(); }
    }, false);
  },

  /* ============================================================= busca */

  bindSearch: function () {
    var self = this;
    var input = $('searchInput');
    var box = $('searchBox');
    var clearBtn = $('btnClearSearch');
    if (!input) return;

    input.addEventListener('focus', function () {
      self.typing = true;
      if (box) box.classList.add('search-on');
    });
    input.addEventListener('blur', function () {
      self.typing = false;
      if (box) box.classList.remove('search-on');
    });

    input.addEventListener('input', function () {
      if (self.searchTimer) clearTimeout(self.searchTimer);
      self.searchTimer = setTimeout(function () {
        self.searchTimer = null;
        self.applySearch(input.value);
      }, 180);
    });

    // Nada de interceptar OK/Enter: o teclado virtual da LG usa essa tecla
    // para fechar sozinho. A lista já filtra enquanto o usuário digita e a
    // seta para baixo leva ao primeiro resultado.

    if (clearBtn) {
      clearBtn.addEventListener('click', function () {
        self.clearSearch(true);
      });
    }
  },

  /** Sai do campo de busca e foca o primeiro resultado (sem cair na estrela). */
  focusFirstResult: function () {
    var holder = $('items');
    var first = holder ? holder.querySelector('.card-item, .channel-row') : null;
    var entry = this.currentList[0];
    if (entry && this.section !== MediaKind.SERIES) this.selectEntry(entry, true);
    if (first) {
      try { first.focus(); } catch (e) { /* ignora */ }
    }
  },

  /** Filtra uma lista pelo nome digitado (usa o índice já normalizado). */
  filterFrom: function (list) {
    var q = fold(this.searchQuery);
    if (!q) return list || [];
    var out = [];
    for (var i = 0; i < (list || []).length; i++) {
      var entry = list[i];
      var key = entry && entry._search;
      if (key == null) key = fold(entry && entry.name);
      if (key.indexOf(q) !== -1) out.push(entry);
    }
    return out;
  },

  /** Filtra a lista carregada (pasta atual) pelo nome digitado. */
  filteredList: function (list) {
    return this.filterFrom(list);
  },

  /**
   * Busca em TODAS as pastas da aba atual: carrega a lista completa uma vez
   * (só com os campos necessários) e guarda como índice. Só a aba atual fica
   * na memória, para não pesar na TV.
   */
  loadSearchIndex: function (kind) {
    var self = this;
    if (!this.source || !this.source.items) return;

    var token = ++this.searchToken;
    this.searchLoading = true;
    this.updateSearchUi();

    this.source.items(kind, null).then(function (all) {
      if (token !== self.searchToken) return;
      self.searchLoading = false;

      if (!all || !all.length) {
        self.updateSearchUi();
        return;
      }

      var index = [];
      for (var i = 0; i < all.length; i++) {
        var entry = all[i];
        if (!entry) continue;
        // Projeção enxuta: sinopse e outros campos longos ficam de fora.
        index.push({
          id: entry.id,
          name: entry.name,
          logo: entry.logo,
          categoryId: entry.categoryId,
          kind: entry.kind,
          containerExtension: entry.containerExtension,
          rating: entry.rating,
          year: entry.year,
          directUrl: null,
          _search: fold(entry.name)
        });
      }
      all.length = 0;
      self.searchIndex = {};
      self.searchIndex[kind] = index;

      if (self.section !== kind || !self.searchQuery) {
        self.updateSearchUi();
        return;
      }

      self.page = 0;
      self.currentList = self.filterFrom(index);
      self.updateSearchUi();
      self.renderItems(self.currentList, false, true);

      if (self.typing) {
        var input = $('searchInput');
        if (input) { try { input.focus(); } catch (e) { /* ignora */ } }
      }
    }, function () {
      if (token !== self.searchToken) return;
      self.searchLoading = false;
      self.updateSearchUi();
    });
  },

  applySearch: function (value) {
    var input = $('searchInput');
    this.searchQuery = String(value || '').replace(/^\s+|\s+$/g, '');
    this.page = 0;

    var q = fold(this.searchQuery);
    var index = this.searchIndex[this.section];

    if (!q) {
      this.currentList = this.baseList;
    } else {
      // Enquanto o índice não chega, filtra a pasta aberta; depois passa a
      // procurar em todas as pastas da aba.
      this.currentList = this.filterFrom(index || this.baseList);
      if (!index && q.length >= 2) this.loadSearchIndex(this.section);
    }

    // O item selecionado pode ter saído do filtro: limpa a prévia.
    if (this.selected && this.indexOfSelected() < 0) {
      this.selected = null;
      this.stopPreview();
      this.hidePreviewCover();
    }

    this.updateSearchUi();

    // Digitando: mantém o foco no campo (teclado aberto) e não seleciona
    // sozinho. O primeiro resultado só ganha foco com OK ou seta para baixo.
    var digitando = this.typing || document.activeElement === input;
    this.renderItems(this.currentList, false, digitando);

    if (digitando && input) {
      try { input.focus(); } catch (e) { /* ignora */ }
    }
  },

  updateSearchUi: function () {
    var input = $('searchInput');
    var clearBtn = $('btnClearSearch');
    var sub = $('tabSub');
    var active = Boolean(this.searchQuery);

    if (input && input.value !== this.searchQuery && document.activeElement !== input) {
      input.value = this.searchQuery;
    }
    if (clearBtn) toggle(clearBtn, active);

    if (!sub) return;
    if (active) {
      var total = this.currentList.length;
      var onde;
      if (this.searchLoading) onde = ' · buscando em todas as pastas…';
      else if (this.searchIndex[this.section]) onde = ' · todas as pastas';
      else onde = ' · nesta pasta';
      sub.textContent = 'Busca: "' + this.searchQuery + '" · ' + total +
        (total === 1 ? ' resultado' : ' resultados') + onde;
    } else {
      sub.textContent = this.session ? sessionName(this.session) : '';
    }
  },

  clearSearch: function (focusInput) {
    this.searchQuery = '';
    if (this.searchTimer) { clearTimeout(this.searchTimer); this.searchTimer = null; }
    var input = $('searchInput');
    if (input) input.value = '';
    this.page = 0;
    this.currentList = this.filteredList(this.baseList);
    this.updateSearchUi();
    this.renderItems(this.currentList, false, Boolean(focusInput));
    if (focusInput && input) {
      try { input.focus(); } catch (e) { /* ignora */ }
    }
  },

  back: function () {
    if (this.isPlayerOpen()) {
      this.closePlayer();
      return;
    }
    if (!$('infoModal').classList.contains('hidden')) {
      this.closeInfo();
      return;
    }
    if (!$('screen-terms').classList.contains('hidden')) {
      if (this.session) this.openSettings();
      else this.exitApp();
      return;
    }
    if (!$('screen-detail').classList.contains('hidden')) {
      this.goHome();
      return;
    }
    if (!$('screen-settings').classList.contains('hidden')) {
      this.openMenu('settings');
      return;
    }
    if (!$('screen-menu').classList.contains('hidden')) {
      this.exitApp();
      return;
    }
    if (!$('screen-home').classList.contains('hidden')) {
      var focused = document.activeElement;
      if (focused && focused.id === 'searchInput') {
        if (this.searchQuery) {
          this.clearSearch(false);
          try { focused.blur(); } catch (e) { /* ignora */ }
          this.focusFirstResult();
          return;
        }
        this.openMenu();
        return;
      }
      if (this.searchQuery) {
        this.clearSearch(false);
        return;
      }
      // Sai da aba e volta para o menu principal (cada aba é fechada).
      this.openMenu();
      return;
    }
    this.exitApp();
  },

  exitApp: function () {
    try {
      if (window.webOS && webOS.platformBack) {
        webOS.platformBack();
        return;
      }
    } catch (e) { /* ignora */ }
    toast('Use o botão Voltar da TV para sair.');
  },

  isPlayerOpen: function () {
    return !$('screen-player').classList.contains('hidden');
  },

  /* ============================================================== login */

  bindLogin: function () {
    var self = this;

    var tabs = $('loginTabs').getElementsByTagName('button');
    for (var i = 0; i < tabs.length; i++) {
      (function (tab) {
        tab.addEventListener('click', function () {
          self.setLoginMode(tab.getAttribute('data-mode'));
        });
      })(tabs[i]);
    }

    $('btnCheck').addEventListener('click', function () {
      self.checkNow();
    });

    var btnDemo = $('btnDemo');
    if (btnDemo) btnDemo.addEventListener('click', function () { self.startDemo(); });

    $('loginForm').addEventListener('submit', function (event) {
      event.preventDefault();
      self.submitLogin();
    });
  },

  loginMode: 'XTREAM',

  setLoginMode: function (mode) {
    this.loginMode = mode;
    var tabs = $('loginTabs').getElementsByTagName('button');
    for (var i = 0; i < tabs.length; i++) {
      var tab = tabs[i];
      if (tab.getAttribute('data-mode') === mode) tab.classList.add('active');
      else tab.classList.remove('active');
    }
    var xtream = mode === 'XTREAM';
    toggle($('fieldHost'), xtream);
    toggle($('fieldUser'), xtream);
    toggle($('fieldPass'), xtream);
    toggle($('fieldM3u'), !xtream);
    $('loginError').textContent = '';
  },

  showLogin: function () {
    var self = this;
    Screens.show('screen-login');
    this.stopPolling();
    this.renderSaved();

    Device.code().then(function (code) {
      self.code = code;
      self.renderActivation(code);
      self.startPolling();
      var active = document.activeElement;
      if (!active || active === document.body) {
        try { $('btnCheck').focus(); } catch (e) { /* ignora */ }
      }
    });

    setTimeout(function () {
      var active = document.activeElement;
      if (!active || active === document.body) {
        try { $('inHost').focus(); } catch (e) { /* ignora */ }
      }
    }, 80);
  },

  renderActivation: function (code) {
    $('macCode').textContent = code;
    $('siteUrl').textContent = Activation.SITE_BASE.replace(/^https?:\/\//, '');

    var holder = $('qrHolder');
    clear(holder);
    try {
      new QRCode(holder, {
        text: Activation.siteLink(code),
        width: 212,
        height: 212,
        colorDark: '#0B0F0C',
        colorLight: '#FFFFFF',
        correctLevel: QRCode.CorrectLevel.M
      });
    } catch (e) {
      holder.textContent = 'QR indisponível';
    }
  },

  setStatus: function (text, state) {
    var box = $('actStatus');
    box.className = 'status' + (state ? ' ' + state : '');
    $('actStatusText').textContent = text;
  },

  startPolling: function () {
    var self = this;
    this.stopPolling();
    this.pollTries = 0;

    function schedule() {
      var delay = self.pollTries < 20 ? 5000 : 20000;
      self.pollTimer = setTimeout(function () {
        self.pollTries++;
        self.checkActivation(false);
        schedule();
      }, delay);
    }
    schedule();
  },

  stopPolling: function () {
    if (this.pollTimer) {
      clearTimeout(this.pollTimer);
      this.pollTimer = null;
    }
  },

  checkNow: function () {
    this.checkActivation(true);
  },

  checkActivation: function (manual) {
    var self = this;
    if (!this.code || this.pollBusy) return;

    this.pollBusy = true;
    if (manual) this.setStatus('Verificando…', '');

    Activation.fetch(this.code).then(function (session) {
      self.pollBusy = false;
      if (session) {
        self.stopPolling();
        self.setStatus('Ativado! Abrindo…', 'ok');
        Store.setSession(session);
        Store.saveList(session);
        toast('TV ativada. Bem-vindo!');
        setTimeout(function () { self.enterHome(session); }, 900);
      } else {
        self.setStatus('Aguardando ativação…', '');
        if (manual) toast('Ainda não há ativação para este código.');
      }
    }, function () {
      self.pollBusy = false;
      if (manual) {
        self.setStatus('Site indisponível. Tentando de novo…', 'err');
      }
    });
  },

  renderSaved: function () {
    var box = $('savedBox');
    var list = Store.savedLists();
    var holder = $('savedList');
    clear(holder);

    if (!list.length) {
      hide(box);
      return;
    }

    var self = this;
    for (var i = 0; i < list.length; i++) {
      (function (session) {
        var button = makeButton('saved-item', sessionName(session));
        button.addEventListener('click', function () {
          Store.setSession(session);
          self.enterHome(session);
        });
        holder.appendChild(button);
      })(list[i]);
    }
    show(box);
  },

  submitLogin: function () {
    var self = this;
    var error = $('loginError');
    error.textContent = '';

    var session;

    if (this.loginMode === 'M3U') {
      var link = $('inM3u').value.trim();
      if (!link) {
        error.textContent = 'Informe o link da lista M3U.';
        return;
      }
      session = { mode: 'M3U', m3uUrl: normalizeRemoteUrl(link), baseUrl: '', username: '', password: '', label: '' };
    } else {
      var host = normalizeBase($('inHost').value);
      var user = $('inUser').value.trim();
      var pass = $('inPass').value;
      if (!host || !user || !pass) {
        error.textContent = 'Preencha servidor, usuário e senha.';
        return;
      }
      session = { mode: 'XTREAM', baseUrl: host, username: user, password: pass, m3uUrl: '', label: '' };
    }

    error.textContent = 'Conectando…';

    var source = createSource(session);
    source.check().then(function (message) {
      if (message) {
        error.textContent = message;
        return;
      }
      Store.setSession(session);
      Store.saveList(session);
      self.enterHome(session);
    }, function (err) {
      error.textContent = 'Falha: ' + (err.message || 'erro de rede');
    });
  },

  /* =============================================================== menu */

  /** Menu principal: Canais, Filmes, Séries e Ajustes. */
  buildMenu: function () {
    var self = this;
    var holder = $('menuCards');
    if (!holder) return;
    clear(holder);

    var entries = [
      { kind: MediaKind.LIVE, label: 'Canais', sub: 'Ao vivo e programação' },
      { kind: MediaKind.VOD, label: 'Filmes', sub: 'Catálogo completo' },
      { kind: MediaKind.SERIES, label: 'Séries', sub: 'Temporadas e episódios' },
      { action: 'settings', label: 'Ajustes', sub: 'Conta, lista e player' }
    ];

    for (var i = 0; i < entries.length; i++) {
      (function (entry, index) {
        var card = makeButton('menu-card', '');
        card.setAttribute('data-kind', entry.kind || entry.action || '');
        card.appendChild(make('span', 'num', pad2(index + 1)));
        card.appendChild(make('span', 'label', entry.label));
        card.appendChild(make('span', 'sub', entry.sub));
        card.addEventListener('click', function () {
          if (entry.kind) self.enterSection(entry.kind);
          else self.openSettings();
        });
        holder.appendChild(card);
      })(entries[i], i);
    }
  },

  openMenu: function (focusKind) {
    var self = this;
    this.stopPreview();
    Screens.show('screen-menu');
    this.buildMenu();
    var alvoKind = focusKind || this.section;
    setTimeout(function () {
      var cards = $('menuCards').querySelectorAll('.menu-card');
      if (!cards.length) return;
      var alvo = cards[0];
      for (var i = 0; i < cards.length; i++) {
        if (cards[i].getAttribute('data-kind') === alvoKind) alvo = cards[i];
      }
      try { alvo.focus(); } catch (e) { /* ignora */ }
    }, 40);
  },

  /** Entra na aba escolhida: a home passa a mostrar só aquele conteúdo. */
  enterSection: function (kind) {
    this.typing = false;
    try {
      if (document.activeElement && document.activeElement.blur) document.activeElement.blur();
    } catch (e) { /* ignora */ }
    Screens.show('screen-home');
    this.setSection(kind);
  },

  /* =============================================================== home */

  enterHome: function (session) {
    this.stopPolling();
    this.session = session;
    this.source = createSource(session);
    this.catCache = {};
    this.itemCache = {};
    this.cacheOrder = [];
    this.page = 0;
    this.currentList = [];
    this.selected = null;
    this.epgPrograms = null;
    this.epgToken++;
    this.stopPreview();

    // Cada aba é um ambiente fechado: o app abre no menu principal.
    this.preload();
    this.openMenu();
  },

  /** Recarrega categorias e itens (botão ⟳ Atualizar do topo). */
  reloadContent: function () {
    this.catCache = {};
    this.itemCache = {};
    this.cacheOrder = [];
    this.page = 0;
    this.currentList = [];
    toast('Conteúdo recarregado.');
    this.setSection(this.section);
  },

  /**
   * Adianta as pastas das outras abas (respostas pequenas do servidor).
   * Assim Canais, Filmes e Séries abrem sem "Carregando…".
   */
  preload: function () {
    var self = this;
    if (!this.source || !this.source.categories) return;
    var kinds = [MediaKind.VOD, MediaKind.SERIES];
    for (var i = 0; i < kinds.length; i++) {
      (function (kind) {
        if (self.catCache[kind]) return;
        self.source.categories(kind).then(function (list) {
          self.catCache[kind] = list || [];
          // Adianta o primeiro lote de itens direto no cache (chave explícita,
          // sem depender de this.section, que ainda é o menu aqui).
          var first = (list && list[0] && list[0].id) || '';
          if (!first || self.itemCache[kind + '|' + first]) return;
          self.source.items(kind, first).then(function (items) {
            if (items && items.length) {
              self.itemCache[kind + '|' + first] = items;
              self.cacheOrder.push(kind + '|' + first);
              self.trimCache();
            } else {
              // Categoria vazia do provedor: guarda tudo como "Tudo".
              self.source.items(kind, null).then(function (all) {
                if (all && all.length) {
                  self.itemCache[kind + '|'] = all;
                  self.cacheOrder.push(kind + '|');
                  self.trimCache();
                }
              }, function () { /* ignora */ });
            }
          }, function () { /* ignora */ });
        }, function () { /* ignora */ });
      })(kinds[i]);
    }
  },

  goHome: function () {
    Screens.show('screen-home');
    setTimeout(function () {
      var first = $('items').querySelector('.card-item, .channel-row');
      if (first) { try { first.focus(); } catch (e) { /* ignora */ } }
    }, 40);
    // Ao voltar do player, religa a prévia do canal escolhido.
    var self = this;
    setTimeout(function () {
      if (self.section === MediaKind.LIVE && self.selected) {
        self.renderPreview(self.selected);
      }
    }, 350);
  },

  setSection: function (kind) {
    var self = this;
    var token = ++this.sectionToken;
    this.section = kind;
    this.activeCat = null;
    this.filter = 'all';
    this.page = 0;
    this.currentList = [];
    this.baseList = [];
    this.searchQuery = '';
    this.searchToken++;
    this.searchLoading = false;
    this.searchIndex = {};
    if (this.searchTimer) { clearTimeout(this.searchTimer); this.searchTimer = null; }
    var searchInput = $('searchInput');
    if (searchInput) searchInput.value = '';
    var clearBtn = $('btnClearSearch');
    if (clearBtn) hide(clearBtn);
    this.selected = null;
    this.epgPrograms = null;
    this.epgToken++;
    this.stopPreview();

    // Cada aba é uma pasta independente: limpa na hora a lista e as
    // categorias da aba anterior, senão o conteúdo antigo fica na tela
    // (ou uma resposta atrasada o traz de volta).
    var holder = $('items');
    if (holder) clear(holder);
    var cats = $('cats');
    if (cats) clear(cats);
    hide($('emptyState'));
    show($('loading'));

    // Em Séries a tela de detalhe já mostra tudo: a prévia lateral sobra.
    toggle($('previewPane'), kind !== MediaKind.SERIES);

    $('tabTitle').textContent = kind === MediaKind.LIVE ? 'Canais'
      : kind === MediaKind.VOD ? 'Filmes' : 'Séries';
    $('tabSub').textContent = this.session ? sessionName(this.session) : '';
    $('panelLabel').textContent = 'CATEGORIAS';

    if (this.catCache[kind]) {
      this.renderCats(this.catCache[kind]);
      this.afterCats(kind, this.catCache[kind]);
      return;
    }

    this.source.categories(kind).then(function (list) {
      self.catCache[kind] = list || [];
      if (self.section !== kind || token !== self.sectionToken) return;
      self.renderCats(self.catCache[kind]);
      self.afterCats(kind, self.catCache[kind]);
    }, function () {
      if (self.section !== kind || token !== self.sectionToken) return;
      self.renderCats([]);
      self.afterCats(kind, []);
    });
  },

  /** Depois das pastas: volta para a pasta usada antes na mesma aba. */
  afterCats: function (kind, list) {
    var salva = this.lastCat[kind];
    var use = null;
    for (var i = 0; i < (list || []).length; i++) {
      if (salva && list[i].id === salva) { use = salva; break; }
    }
    // Canais: sem pasta salva abre em "Tudo"; com pasta salva, volta nela.
    if (kind === MediaKind.LIVE) {
      this.selectCat(use);
      return;
    }
    if (!list || !list.length) {
      this.currentList = [];
      this.renderItems([]);
      return;
    }
    // Se o preload já achou uma pasta com conteúdo, abre nela direto (sem
    // refazer requisições e sem pedir "todos" — são 8 MB e derrubam a TV).
    // A pasta salva pode estar vazia no provedor: nela a lista abriria vazia.
    var cachedCat = null;
    for (var key in this.itemCache) {
      if (!Object.prototype.hasOwnProperty.call(this.itemCache, key)) continue;
      if (key.indexOf(kind + '|') !== 0) continue;
      var cached = this.itemCache[key];
      if (cached && cached.length) {
        var cat = key.substring(kind.length + 1);
        if (cat) { cachedCat = cat; break; }
      }
    }
    if (cachedCat) use = cachedCat;
    this.selectCat(use || list[0].id);
  },

  renderCats: function (list) {
    var self = this;
    var holder = $('cats');
    clear(holder);

    holder.appendChild(this.panelItem('Tudo', null,
      this.filter === 'all' && this.activeCat === null,
      function () { self.selectFilter('all'); }));

    holder.appendChild(this.panelItem('Favoritos', Store.favorites().length,
      this.filter === 'favorites',
      function () { self.selectFilter('favorites'); }));

    holder.appendChild(this.panelItem('Visto recentemente', Store.recents().length,
      this.filter === 'recents',
      function () { self.selectFilter('recents'); }));

    // "Tudo" só nos canais. Em filmes/séries a lista completa passa de
    // 8 MB e não cabe na memória da TV: o usuário escolhe a pasta.
    for (var i = 0; i < list.length; i++) {
      (function (cat) {
        var item = self.panelItem(cat.name, null, false,
          function () { self.selectCat(cat.id); });
        item.setAttribute('data-cat', cat.id);
        holder.appendChild(item);
      })(list[i]);
    }

    this.markPanel();
  },

  /** Item do painel lateral (Tudo, Favoritos, Recentes ou uma pasta). */
  panelItem: function (label, count, selected, onClick) {
    var button = makeButton('panel-item', '');
    button.appendChild(make('span', 'label', label));
    if (count) button.appendChild(make('span', 'count', String(count)));
    if (selected) button.classList.add('active');
    button.addEventListener('click', onClick);
    return button;
  },

  selectFilter: function (filter) {
    if (this.searchQuery) this.clearSearch(false);
    this.filter = filter;
    this.activeCat = null;
    this.page = 0;
    this.markPanel();
    this.loadItems(null);
  },

  selectCat: function (catId) {
    if (this.searchQuery) this.clearSearch(false);
    this.filter = 'all';
    this.activeCat = catId;
    if (catId) this.lastCat[this.section] = catId;
    this.page = 0;
    this.markPanel();
    this.loadItemsWithFallback(catId);
  },

  /** Marca no painel o item que está ativo. */
  markPanel: function () {
    var buttons = $('cats').getElementsByTagName('button');
    for (var i = 0; i < buttons.length; i++) {
      var label = buttons[i].getElementsByTagName('span')[0];
      var name = label ? label.textContent : '';
      var catId = buttons[i].getAttribute('data-cat') || '';
      var on = false;

      if (name === 'Tudo') on = this.filter === 'all' && this.activeCat === null;
      else if (name === 'Favoritos') on = this.filter === 'favorites';
      else if (name === 'Visto recentemente') on = this.filter === 'recents';
      else on = this.filter === 'all' && (this.activeCat || '') === catId;

      if (on) buttons[i].classList.add('active');
      else buttons[i].classList.remove('active');
    }
  },

  /**
   * Busca a primeira categoria com conteúdo. Alguns provedores devolvem
   * categorias vazias (ou categorias de série dentro de filmes); nesse caso
   * avançamos para a próxima para a lista nunca abrir vazia.
   */
  loadItemsWithFallback: function (catId, triesLeft, silent) {
    var self = this;
    if (typeof triesLeft !== 'number') triesLeft = 5;
    this.loadItems(catId, function (list) {
      if (list && list.length) return;
      function useAll() {
        // Se o preload já guardou "todos", usa o cache (não refaz a busca).
        var allKey = self.section + '|';
        var hasAll = self.itemCache[allKey] && self.itemCache[allKey].length;
        if (!silent) {
          self.activeCat = null;
          self.filter = 'all';
          self.markPanel();
        }
        if (hasAll) {
          self.baseList = self.itemCache[allKey];
          self.currentList = self.filteredList(self.baseList);
          self.renderItems(self.currentList);
        } else {
          // Nenhuma categoria tem conteúdo: o provedor listou categorias erradas
          // (ex.: séries dentro de filmes). Mostra tudo, sem filtro de categoria.
          self.loadItems(null);
        }
      }
      if (triesLeft <= 0) { useAll(); return; }
      var cats = self.catCache[self.section] || [];
      var idx = -1;
      for (var i = 0; i < cats.length; i++) {
        if (cats[i].id === catId) { idx = i; break; }
      }
      // Tenta as próximas e, se não houver, as anteriores.
      var order = [];
      for (var j = idx + 1; j < cats.length; j++) order.push(cats[j].id);
      for (var k = 0; k < idx; k++) order.push(cats[k].id);
      if (!order.length) { useAll(); return; }
      if (!silent) {
        self.activeCat = order[0];
        self.lastCat[self.section] = order[0];
        self.markPanel();
      }
      self.loadItemsWithFallback(order[0], triesLeft - 1, silent);
    });
  },

  loadItems: function (catId, onEmpty) {
    var self = this;
    var kind = this.section;
    var token = this.sectionToken;
    var cat = catId || '';
    var key = kind + '|' + cat;
    this.page = 0;
    show($('loading'));
    hide($('emptyState'));

    // Troca de pasta é como abrir outra pasta: a lista antiga sai da tela
    // imediatamente (nada de item da pasta anterior clicável durante o load).
    this.baseList = [];
    this.currentList = [];
    this.selected = null;
    this.stopPreview();
    var holder = $('items');
    if (holder) clear(holder);

    if (this.filter !== 'all') {
      var saved = this.filter === 'favorites' ? Store.favorites() : Store.recents();
      var list = [];
      for (var i = 0; i < saved.length; i++) {
        if (saved[i].kind === kind) list.push(saved[i]);
      }
      // Favoritos seguem a ordenação escolhida; "recentes" fica por data de uso.
      if (this.filter === 'favorites' && Store.sortMode() === 'az') list = sortByName(list);
      this.baseList = list;
      this.currentList = this.filteredList(list);
      this.updateSearchUi();
      this.renderItems(this.currentList);
      return;
    }

    if (this.itemCache[key]) {
      this.baseList = this.itemCache[key];
      this.currentList = this.filteredList(this.baseList);
      this.updateSearchUi();
      this.renderItems(this.currentList);
      return;
    }

    this.source.items(kind, catId).then(function (list) {
      list = list || [];
      if (!list.length) {
        if (typeof onEmpty === 'function') onEmpty(list);
        hide($('loading'));
        return;
      }
      if (Store.sortMode() === 'az') list = sortByName(list);
      self.itemCache[key] = list;
      self.cacheOrder.push(key);
      self.trimCache();

      // Resposta de uma aba/pasta que já não está aberta: guarda no cache,
      // mas não mexe na tela (era isso que misturava Canais com Filmes).
      if (self.section !== kind || self.sectionToken !== token ||
          (self.activeCat || '') !== cat) return;

      self.baseList = self.itemCache[key];
      self.currentList = self.filteredList(self.baseList);
      self.updateSearchUi();
      self.renderItems(self.currentList);
    }, function (err) {
      if (self.section !== kind || self.sectionToken !== token ||
          (self.activeCat || '') !== cat) return;
      hide($('loading'));
      $('emptyState').classList.remove('hidden');
      $('emptyState').querySelector('.empty-sub').textContent = err.message || 'Falha ao carregar.';
    });
  },

  /** Mantém no máximo 8 pastas em memória (TV tem pouca RAM). */
  trimCache: function () {
    while (this.cacheOrder.length > 8) {
      var old = this.cacheOrder.shift();
      if (old !== this.section + '|' + (this.activeCat || '')) delete this.itemCache[old];
    }
  },

  goPage: function (delta) {
    var total = Math.ceil(this.currentList.length / PAGE_SIZE);
    var next = this.page + delta;
    if (next < 0 || next >= total) return;
    this.page = next;
    this.renderItems(this.currentList, true);
    try { $('items').scrollTop = 0; } catch (e) { /* ignora */ }
  },

  renderItems: function (list, keepPage, skipAutoSelect) {
    var self = this;
    var holder = $('items');
    clear(holder);
    Thumbs.reset();
    hide($('loading'));

    if (!list || !list.length) {
      show($('emptyState'));
      this.selected = null;
      this.stopPreview();
      var title = 'Nada por aqui ainda';
      var sub = 'Escolha outra pasta na lista ao lado.';
      if (this.searchQuery) {
        title = 'Nenhum resultado';
        sub = 'Nenhum nome combina com "' + this.searchQuery + '". Limpe a busca ou tente outra palavra.';
      } else if (this.filter === 'favorites') {
        title = 'Nenhum favorito ainda';
        sub = 'Aperte a estrela ☆ de um item para salvar aqui.';
      } else if (this.filter === 'recents') {
        title = 'Nada visto ainda';
        sub = 'Os itens que você abrir aparecem nesta lista.';
      }
      $('emptyState').querySelector('.empty-title').textContent = title;
      $('emptyState').querySelector('.empty-sub').textContent = sub;
      return;
    }

    hide($('emptyState'));

    if (!keepPage) this.page = 0;
    var total = Math.ceil(list.length / PAGE_SIZE);
    if (this.page >= total) this.page = total - 1;
    if (this.page < 0) this.page = 0;

    var start = this.page * PAGE_SIZE;
    var end = Math.min(start + PAGE_SIZE, list.length);

    var frag = document.createDocumentFragment();
    for (var i = start; i < end; i++) {
      frag.appendChild(this.section === MediaKind.LIVE
        ? this.buildChannelRow(list[i], i)
        : this.buildCard(list[i]));
    }
    holder.appendChild(frag);

    if (total > 1) holder.appendChild(this.buildPager(total));

    // Só move o foco quando a home está visível e o usuário NÃO está
    // digitando na busca (senão o teclado da TV fecharia a cada letra).
    if (!$('screen-home').classList.contains('hidden') && !this.typing) {
      var first = holder.querySelector('.card-item, .channel-row');
      if (first) {
        try { first.focus(); } catch (e) { /* ignora */ }
      }
    }

    // Como no Android, o primeiro item já aparece na prévia lateral.
    if (!skipAutoSelect && this.section !== MediaKind.SERIES && list[start] &&
        !$('screen-home').classList.contains('hidden')) {
      this.selectEntry(list[start], true);
    }
  },

  /** Linha de canal: número, logo, nome e estrela. */
  buildChannelRow: function (entry, index) {
    var self = this;
    var row = make('div', 'channel-row focusable');
    row.setAttribute('tabindex', '0');
    row.setAttribute('role', 'button');
    row.setAttribute('data-id', entry.id);

    row.appendChild(make('span', 'num', String(index + 1)));

    var logo = make('span', 'logo');
    if (entry.logo) {
      Thumbs.set(logo, entry.logo);
    }
    row.appendChild(logo);

    row.appendChild(make('span', 'name', entry.name));

    var favorite = Store.isFavorite(entry);
    var star = make('span', 'star focusable', favorite ? '★' : '☆');
    star.setAttribute('tabindex', '0');
    star.style.color = favorite ? '#FFC107' : '#A8C2B0';
    star.addEventListener('click', function (event) {
      if (event && event.stopPropagation) event.stopPropagation();
      var now = Store.toggleFavorite(entry);
      star.textContent = now ? '★' : '☆';
      star.style.color = now ? '#FFC107' : '#A8C2B0';
      toast(now ? 'Adicionado aos favoritos.' : 'Removido dos favoritos.');
    });
    row.appendChild(star);

    row.addEventListener('click', function () {
      if (self.selected && self.selected.id === entry.id) self.playEntry(entry);
      else self.selectEntry(entry);
    });

    return row;
  },

  /** Barra "Voltar / Próximo" entre as páginas da pasta. */
  buildPager: function (total) {
    var self = this;
    var row = make('div', 'pager');

    var prev = makeButton('pager-btn', '◀ Voltar');
    prev.setAttribute('data-page', 'prev');
    if (this.page === 0) prev.disabled = true;
    prev.addEventListener('click', function () {
      self.goPage(-1);
    });

    var label = make('span', 'pager-info', 'Página ' + (this.page + 1) + ' de ' + total);

    var next = makeButton('pager-btn', 'Próximo ▶');
    next.setAttribute('data-page', 'next');
    if (this.page >= total - 1) next.disabled = true;
    next.addEventListener('click', function () {
      self.goPage(1);
    });

    row.appendChild(prev);
    row.appendChild(label);
    row.appendChild(next);
    return row;
  },

  /* ======================================================= prévia lateral */

  bindPreview: function () {
    var self = this;

    var pv = $('previewVideo');
    pv.addEventListener('playing', function () {
      self.previewFailed = false;
      self.hidePreviewCover();
      self.previewStatus('', false);
    });
    pv.addEventListener('waiting', function () {
      if (self.previewUrl && !self.previewFailed && pv.currentTime === 0) {
        self.previewStatus('Carregando…', false);
      }
    });
    pv.addEventListener('stalled', function () {
      if (self.previewUrl && !self.previewFailed && pv.currentTime === 0) {
        self.previewStatus('Carregando…', false);
      }
    });
    pv.addEventListener('error', function () {
      if (self.previewUrl) {
        self.previewFailed = true;
        self.previewStatus('Prévia indisponível neste canal.', true);
      }
    });

    $('btnWatch').addEventListener('click', function () {
      var entry = self.ensureSelection();
      if (entry) self.playEntry(entry);
    });

    $('btnPrevItem').addEventListener('click', function () { self.stepItem(-1); });
    $('btnNextItem').addEventListener('click', function () { self.stepItem(1); });

    $('btnFavItem').addEventListener('click', function () {
      var entry = self.ensureSelection();
      if (!entry) return;
      var now = Store.toggleFavorite(entry);
      if (self.selected && String(self.selected.id) === String(entry.id)) self.updateFavStar();
      toast(now ? 'Adicionado aos favoritos.' : 'Removido dos favoritos.');
    });

    $('btnPrevPlay').addEventListener('click', function () {
      self.stepPlayback(-1);
      self.keepPlayerFocus('btnPrevPlay');
    });
    $('btnNextPlay').addEventListener('click', function () {
      self.stepPlayback(1);
      self.keepPlayerFocus('btnNextPlay');
    });

    // Mantém AGORA / A SEGUIR atualizados sem nova requisição.
    setInterval(function () {
      if (self.section === MediaKind.LIVE &&
          !$('screen-home').classList.contains('hidden')) {
        self.renderEpg(self.epgPrograms);
      }
    }, 60000);
  },

  /**
   * Garante um item selecionado para os botões da prévia (☆ e Assistir).
   * Se nada estiver selecionado, usa o primeiro item da lista visível.
   */
  ensureSelection: function () {
    if (this.selected) return this.selected;
    var node = document.querySelector('#items [data-id]');
    var id = node ? node.getAttribute('data-id') : null;
    for (var i = 0; i < this.currentList.length; i++) {
      if (id != null && String(this.currentList[i].id) === String(id)) {
        this.selectEntry(this.currentList[i], true);
        return this.currentList[i];
      }
    }
    var first = this.currentList[0];
    if (first) this.selectEntry(first, true);
    return first || null;
  },

  selectEntry: function (entry, silent) {
    if (!entry || this.section === MediaKind.SERIES) return;
    this.selected = entry;

    // Anterior/Próximo percorre a lista inteira: se o item cair em outra
    // página, vira a página sozinho (como no app Android).
    var index = this.indexOfSelected();
    var page = index < 0 ? this.page : Math.floor(index / PAGE_SIZE);
    if (page !== this.page) {
      this.page = page;
      this.renderItems(this.currentList, true, true);
      try { $('items').scrollTop = 0; } catch (e) { /* ignora */ }
    }

    this.markSelected();
    this.renderPreview(entry);
    if (!silent) {
      var node = document.querySelector('#items [data-id="' + entry.id + '"]');
      if (node) {
        try { node.scrollIntoView({ block: 'nearest' }); } catch (e) { /* ignora */ }
      }
    }
  },

  markSelected: function () {
    var nodes = document.querySelectorAll('#items [data-id]');
    var id = this.selected ? this.selected.id : null;
    for (var i = 0; i < nodes.length; i++) {
      if (nodes[i].getAttribute('data-id') === id) nodes[i].classList.add('selected');
      else nodes[i].classList.remove('selected');
    }
  },

  indexOfSelected: function () {
    var id = this.selected ? this.selected.id : null;
    if (!id) return -1;
    for (var i = 0; i < this.currentList.length; i++) {
      if (this.currentList[i].id === id) return i;
    }
    return -1;
  },

  stepItem: function (delta) {
    var index = this.indexOfSelected();
    if (index < 0) return;
    var next = index + delta;
    if (next < 0 || next >= this.currentList.length) return;
    this.selectEntry(this.currentList[next]);
  },

  categoryName: function (entry) {
    var list = this.catCache[this.section] || [];
    for (var i = 0; i < list.length; i++) {
      if (String(list[i].id) === String(entry.categoryId)) return list[i].name;
    }
    return '';
  },

  renderPreview: function (entry) {
    var live = entry.kind === MediaKind.LIVE;

    toggle($('previewVideo'), live);
    toggle($('previewPoster'), !live);
    toggle($('previewExtra'), live);
    $('previewBadge').textContent = live ? 'AO VIVO' : 'FILME';
    $('previewBadge').className = 'preview-badge' + (live ? '' : ' vod');
    $('previewTitle').textContent = entry.name;

    var meta = [];
    if (live) {
      var cat = this.categoryName(entry);
      if (cat) meta.push(cat);
      meta.push('Ao vivo');
    } else {
      if (entry.year) meta.push(String(entry.year));
      if (entry.rating) meta.push('★ ' + Number(entry.rating).toFixed(1));
    }
    $('previewMeta').textContent = meta.join('   ·   ');

    var plot = entry.plot || '';
    toggle($('previewPlot'), !live && !!plot);
    $('previewPlot').textContent = plot;

    if (live) {
      this.epgPrograms = null;
      this.epgToken++;

      var url = this.source.playUrl(entry);
      var video = $('previewVideo');
      var jaRodando = !!url && this.previewUrl === url && video &&
        video.readyState >= 2 && !video.paused;

      if (jaRodando) {
        this.hidePreviewCover();
        this.previewStatus('', false);
      } else {
        this.showPreviewCover(entry);
        this.previewStatus('Conectando…', false);
      }
      // Só conecta depois que o usuário para de navegar: abrir um stream por
      // linha (segurando a seta) derrubava a TV.
      this.scheduleLivePreview(entry, url);
    } else {
      this.stopPreview();
      this.epgPrograms = null;
      this.epgToken++;
      this.vodToken++;
      this.hidePreviewCover();
      $('previewPoster').style.backgroundImage = entry.logo
        ? 'url("' + String(entry.logo).replace(/"/g, '%22') + '")'
        : '';
      show($('previewPoster'));
      this.scheduleSynopsis(entry);
    }

    this.updateFavStar();
    this.updateStepButtons();
  },

  /**
   * Abre a prévia do canal só quando a navegação para.
   * Sem isso, cada linha visitada abria um stream novo — segurando a seta a
   * TV chegava a abrir dezenas de conexões e travava.
   */
  scheduleLivePreview: function (entry, url) {
    var self = this;
    if (this.previewDebounce) {
      clearTimeout(this.previewDebounce);
      this.previewDebounce = null;
    }
    if (!url) return;
    this.previewDebounce = setTimeout(function () {
      self.previewDebounce = null;
      if (self.section !== MediaKind.LIVE) return;
      if (!self.selected || String(self.selected.id) !== String(entry.id)) return;
      self.startPreview(url);
      self.loadEpg(entry);
    }, 450);
  },

  /** Sinopse também espera a navegação parar (uma requisição por item). */
  scheduleSynopsis: function (entry) {
    var self = this;
    if (this.synopsisDebounce) {
      clearTimeout(this.synopsisDebounce);
      this.synopsisDebounce = null;
    }
    this.synopsisDebounce = setTimeout(function () {
      self.synopsisDebounce = null;
      if (self.section === MediaKind.LIVE) return;
      if (!self.selected || String(self.selected.id) !== String(entry.id)) return;
      self.loadSynopsis(entry);
    }, 300);
  },

  /** Sinopse do filme: a lista do servidor não traz o texto, só o detalhe. */
  loadSynopsis: function (entry) {
    var self = this;
    var token = ++this.vodToken;

    if (this.vodCache[entry.id]) {
      this.showSynopsis(entry, this.vodCache[entry.id]);
      return;
    }
    if (entry.plot) {
      show($('previewPlot'));
      return;
    }
    if (!this.source || !this.source.vodInfo) {
      this.showNoSynopsis();
      return;
    }

    $('previewPlot').textContent = 'Carregando sinopse…';
    show($('previewPlot'));

    this.source.vodInfo(entry.id).then(function (info) {
      if (token !== self.vodToken) return;
      if (!info || !info.plot) {
        self.showNoSynopsis();
        return;
      }
      self.vodCache[entry.id] = info;
      entry.plot = info.plot;
      if (!entry.year && info.year) entry.year = info.year;
      if (!entry.rating && info.rating) entry.rating = info.rating;
      self.showSynopsis(entry, info);
    }, function () {
      if (token !== self.vodToken) return;
      self.showNoSynopsis();
    });
  },

  showNoSynopsis: function () {
    var el = $('previewPlot');
    if (!el) return;
    el.textContent = 'Sinopse não disponível para este título.';
    show(el);
  },

  showSynopsis: function (entry, info) {
    var plot = (info && info.plot) || entry.plot || '';
    if (!plot) {
      this.showNoSynopsis();
      return;
    }
    $('previewPlot').textContent = plot;
    show($('previewPlot'));

    var meta = [];
    if (entry.year) meta.push(String(entry.year));
    if (entry.rating) meta.push('★ ' + Number(entry.rating).toFixed(1));
    if (info && info.genre) meta.push(String(info.genre).split(',')[0]);
    if (meta.length) $('previewMeta').textContent = meta.join('   ·   ');
  },

  updateFavStar: function () {
    var star = $('btnFavItem');
    if (!star) return;
    var favorite = this.selected ? Store.isFavorite(this.selected) : false;
    star.textContent = favorite ? '★' : '☆';
    star.style.color = favorite ? '#FFC107' : '#FFFFFF';
  },

  updateStepButtons: function () {
    var index = this.indexOfSelected();
    var prev = $('btnPrevItem');
    var next = $('btnNextItem');
    if (prev) prev.disabled = index <= 0;
    if (next) next.disabled = index < 0 || index >= this.currentList.length - 1;
  },

  /** Capa com o logo do canal enquanto o vídeo conecta (evita a tela preta). */
  showPreviewCover: function (entry) {
    var poster = $('previewPoster');
    if (!poster) return;
    poster.style.backgroundImage = (entry && entry.logo)
      ? 'url("' + String(entry.logo).replace(/"/g, '%22') + '")'
      : '';
    show(poster);
  },

  hidePreviewCover: function () {
    hide($('previewPoster'));
  },

  previewStatus: function (text, isError) {
    var el = $('previewStatus');
    if (!el) return;
    if (!text) {
      hide(el);
      return;
    }
    el.textContent = text;
    el.className = 'preview-status' + (isError ? ' error' : '');
    show(el);
  },

  startPreview: function (url) {
    // Com o player aberto, um segundo video decodificando trava a TV.
    if (!url || (window.App && App.isPlayerOpen())) return;
    if (this.previewUrl === url) {
      var atual = $('previewVideo');
      if (atual && atual.readyState >= 2 && !atual.paused) return;
    }
    this.stopPreview();

    var video = $('previewVideo');
    if (!video) return;
    this.previewUrl = url;
    try {
      video.muted = true;
      video.src = url;
      var started = video.play();
      if (started && started.catch) started.catch(function () { /* ignora */ });
    } catch (e) { /* ignora */ }

    var self = this;
    this.previewTimer = setTimeout(function () {
      self.previewTimer = null;
      if (!self.previewUrl || self.previewUrl !== url) return;
      var v = $('previewVideo');
      if (!v) return;
      if (v.readyState < 2) {
        self.previewFailed = true;
        self.previewStatus('Prévia indisponível neste canal.', true);
      }
    }, 9000);
  },

  stopPreview: function () {
    this.previewUrl = null;
    this.previewFailed = false;
    if (this.previewDebounce) {
      clearTimeout(this.previewDebounce);
      this.previewDebounce = null;
    }
    if (this.previewTimer) {
      clearTimeout(this.previewTimer);
      this.previewTimer = null;
    }
    var video = $('previewVideo');
    if (video) {
      try {
        video.pause();
        video.removeAttribute('src');
        video.load();
      } catch (e) { /* ignora */ }
    }
    this.previewStatus('', false);
  },

  nowMinutes: function () {
    var now = new Date();
    return now.getHours() * 60 + now.getMinutes();
  },

  loadEpg: function (entry) {
    var self = this;
    var token = ++this.epgToken;
    this.epgPrograms = null;

    var now = $('epgNow');
    now.className = 'epg-now dim';
    now.textContent = 'Consultando programação…';
    clear($('epgList'));

    Epg.board().then(function (board) {
      if (token !== self.epgToken) return null;
      var found = Epg.find(board, entry.name);
      if (!found) {
        now.className = 'epg-now dim';
        now.textContent = 'Programação não encontrada para este canal.';
        return null;
      }
      return Epg.schedule(found.code).then(function (day) {
        if (token !== self.epgToken) return;
        var programs = (day && day.length) ? day : found.programs;
        self.epgPrograms = programs;
        self.renderEpg(programs);
      });
    }, function () {
      if (token !== self.epgToken) return;
      now.className = 'epg-now dim';
      now.textContent = 'Programação indisponível agora.';
    });
  },

  renderEpg: function (programs) {
    var now = $('epgNow');
    var list = $('epgList');
    if (!now || !list) return;

    clear(list);

    if (!programs || !programs.length) {
      now.className = 'epg-now dim';
      now.textContent = 'Programação indisponível para este canal.';
      return;
    }

    var minutes = this.nowMinutes();
    var current = null;
    var upcoming = [];

    for (var i = 0; i < programs.length; i++) {
      var program = programs[i];
      if (program.minutes <= minutes) {
        current = program;
      } else {
        upcoming.push(program);
        if (upcoming.length >= 5) break;
      }
    }

    if (current) {
      now.className = 'epg-now';
      clear(now);
      now.appendChild(make('span', 't', current.start));
      now.appendChild(document.createTextNode(current.title));
      if (current.genre) now.appendChild(make('span', 'g', current.genre));
    } else {
      now.className = 'epg-now dim';
      now.textContent = 'Sem programa agora.';
    }

    for (var j = 0; j < upcoming.length; j++) {
      var row = make('div', 'epg-item');
      row.appendChild(make('span', 't', upcoming[j].start));
      row.appendChild(make('span', 'n', upcoming[j].title));
      list.appendChild(row);
    }
  },

  buildCard: function (entry) {
    var self = this;
    var card = make('div', 'card-item focusable' + (entry.kind === MediaKind.LIVE ? ' live' : ''));
    card.setAttribute('tabindex', '0');
    card.setAttribute('role', 'button');
    card.setAttribute('data-id', entry.id);

    var thumb = make('div', 'thumb');
    if (entry.logo) {
      Thumbs.set(thumb, entry.logo);
    } else {
      thumb.textContent = (entry.name || '?').charAt(0).toUpperCase();
    }

    if (entry.rating && Number(entry.rating) > 0) {
      thumb.appendChild(make('span', 'badge', Number(entry.rating).toFixed(1)));
    }

    // Estrela de favorito, como no app Android.
    var favorite = Store.isFavorite(entry);
    var star = make('span', 'star focusable', favorite ? '★' : '☆');
    star.setAttribute('tabindex', '0');
    star.style.color = favorite ? '#FFC107' : '#FFFFFF';
    star.addEventListener('click', function (event) {
      if (event && event.stopPropagation) event.stopPropagation();
      var now = Store.toggleFavorite(entry);
      star.textContent = now ? '★' : '☆';
      star.style.color = now ? '#FFC107' : '#FFFFFF';
      toast(now ? 'Adicionado aos favoritos.' : 'Removido dos favoritos.');
    });
    thumb.appendChild(star);

    var name = make('div', 'name', entry.name);
    card.appendChild(thumb);
    card.appendChild(name);

    card.addEventListener('click', function () {
      if (entry.kind === MediaKind.SERIES) {
        self.openDetail(entry);
      } else if (self.selected && self.selected.id === entry.id) {
        self.playEntry(entry);
      } else {
        self.selectEntry(entry);
      }
    });

    return card;
  },

  /* ============================================================= detalhe */

  openDetail: function (entry) {
    var self = this;
    this.detailItem = entry;
    this.stopPreview();
    this.updateDetailNav();

    Screens.show('screen-detail');
    $('detailTitle').textContent = entry.name;
    $('detailMeta').textContent = '';
    $('detailPlot').textContent = 'Carregando…';
    $('detailPoster').style.backgroundImage = entry.logo ? 'url("' + String(entry.logo).replace(/"/g, '%22') + '")' : '';
    clear($('seasonTabs'));
    clear($('episodes'));
    $('episodes').textContent = 'Carregando…';

    this.source.seriesInfo(entry.id).then(function (detail) {
      if (!detail) {
        $('detailPlot').textContent = 'Não foi possível carregar esta série.';
        $('episodes').textContent = '';
        return;
      }
      self.detail = detail;
      self.renderDetail(detail);
    }, function () {
      $('detailPlot').textContent = 'Não foi possível carregar esta série.';
      $('episodes').textContent = '';
    });
  },

  updateDetailNav: function () {
    var index = -1;
    if (this.detailItem) {
      for (var i = 0; i < this.currentList.length; i++) {
        if (this.currentList[i].id === this.detailItem.id) { index = i; break; }
      }
    }
    var prev = $('btnPrevSerie');
    var next = $('btnNextSerie');
    if (prev) prev.disabled = index <= 0;
    if (next) next.disabled = index < 0 || index >= this.currentList.length - 1;
  },

  stepDetail: function (delta) {
    var index = -1;
    if (this.detailItem) {
      for (var i = 0; i < this.currentList.length; i++) {
        if (this.currentList[i].id === this.detailItem.id) { index = i; break; }
      }
    }
    if (index < 0) return;
    var next = index + delta;
    if (next < 0 || next >= this.currentList.length) return;
    this.openDetail(this.currentList[next]);
  },

  renderDetail: function (detail) {
    var self = this;

    $('detailTitle').textContent = detail.name;
    $('detailPlot').textContent = detail.plot || 'Sem descrição.';
    if (detail.cover) {
      $('detailPoster').style.backgroundImage = 'url("' + String(detail.cover).replace(/"/g, '%22') + '")';
    }

    var meta = [];
    if (detail.genre) meta.push(detail.genre);
    if (detail.releaseDate) meta.push(String(detail.releaseDate).substring(0, 4));
    if (detail.rating) meta.push('★ ' + detail.rating.toFixed(1));
    var total = 0;
    for (var i = 0; i < detail.seasons.length; i++) total += detail.seasons[i].episodes.length;
    meta.push(total + (total === 1 ? ' episódio' : ' episódios'));
    $('detailMeta').textContent = meta.join('   ·   ');

    var tabs = $('seasonTabs');
    clear(tabs);
    if (detail.seasons.length > 1) {
      for (var s = 0; s < detail.seasons.length; s++) {
        (function (season, index) {
          var button = makeButton('season' + (index === 0 ? ' active' : ''), 'Temporada ' + season.number);
          button.addEventListener('click', function () {
            var all = tabs.getElementsByTagName('button');
            for (var k = 0; k < all.length; k++) all[k].classList.remove('active');
            button.classList.add('active');
            self.renderEpisodes(season);
          });
          tabs.appendChild(button);
        })(detail.seasons[s], s);
      }
    }

    if (detail.seasons.length) {
      this.renderEpisodes(detail.seasons[0]);
    } else {
      $('episodes').textContent = 'Nenhum episódio disponível.';
    }

    setTimeout(function () {
      if (App.isPlayerOpen() || $('screen-detail').classList.contains('hidden')) return;
      var first = document.querySelector('#episodes .episode') ||
        document.querySelector('#seasonTabs .season');
      if (first) { try { first.focus(); } catch (e) { /* ignora */ } }
    }, 40);
  },

  renderEpisodes: function (season) {
    var self = this;
    var holder = $('episodes');
    clear(holder);

    if (!season.episodes.length) {
      holder.textContent = 'Nenhum episódio nesta temporada.';
      return;
    }

    for (var i = 0; i < season.episodes.length; i++) {
      (function (episode, index) {
        var button = makeButton('episode', '');
        button.appendChild(make('span', 'num', 'T' + episode.season + ' E' + episode.number));
        button.appendChild(make('span', 'ep-name', episode.title));
        button.addEventListener('click', function () {
          self.playEpisode(episode, season, index);
        });
        holder.appendChild(button);
      })(season.episodes[i], i);
    }
  },

  /* ============================================================== player */

  /** Entra no modo demonstração: reproduz os clipes públicos em sequência. */
  startDemo: function () {
    this.demoMode = true;
    this.stopPolling();
    this.playDemo(0);
  },

  /** Abre o clipe de índice informado. Devolve false quando a fila acabou. */
  playDemo: function (index) {
    if (index < 0 || index >= DEMO_ITEMS.length) return false;
    this.demoIndex = index;
    var item = DEMO_ITEMS[index];
    this.playing = null;
    this.playingSeason = null;
    this.playingEpIndex = -1;
    Player.open(item.url, item.title, false, null);
    this.updatePlayerNav();
    return true;
  },

  playEntry: function (entry) {
    var url = this.source.playUrl(entry);
    if (!url) {
      toast('Não foi possível montar o endereço deste item.');
      return;
    }
    this.playing = entry;
    this.playingSeason = null;
    this.playingEpIndex = -1;
    this.selected = entry;
    this.stopPreview();
    Player.open(url, entry.name, entry.kind === MediaKind.LIVE, entry.id);
    this.updatePlayerNav();
    Store.addRecent(entry);
  },

  playEpisode: function (episode, season, index) {
    var url = this.source.episodeUrl(episode);
    if (!url) {
      toast('Não foi possível montar o endereço deste episódio.');
      return false;
    }
    this.playing = null;
    this.playingSeason = season || null;
    this.playingEpIndex = typeof index === 'number' ? index : -1;
    var name = this.detail ? this.detail.name : 'Episódio';
    Player.open(url, name + ' - T' + episode.season + ' E' + episode.number + ' - ' + episode.title, false, episode.id);
    this.updatePlayerNav();
    return true;
  },

  /**
   * Chamado quando o vídeo termina.
   * Série: abre o próximo episódio sozinho (e a temporada seguinte, se acabar a atual).
   * Devolve true quando já começou outro vídeo.
   */
  onPlaybackEnded: function () {
    if (this.demoMode) return this.playDemo(this.demoIndex + 1);
    if (!this.playingSeason) return false;

    var season = this.playingSeason;
    var eps = season.episodes || [];
    var next = this.playingEpIndex + 1;

    if (next >= 0 && next < eps.length) {
      return this.playEpisode(eps[next], season, next);
    }

    var following = this.seasonAfter(season);
    if (following && following.episodes && following.episodes.length) {
      if (App.isPlayerOpen()) {
        this.renderEpisodes(following);
        var tabs = seasonTabs;
        var buttons = tabs ? tabs.getElementsByTagName('button') : [];
        var seasons = (this.detail && this.detail.seasons) || [];
        for (var i = 0; i < buttons.length; i++) {
          if (seasons[i] && seasons[i].number === following.number) buttons[i].classList.add('active');
          else buttons[i].classList.remove('active');
        }
      } else {
        this.showSeason(following);
      }
      return this.playEpisode(following.episodes[0], following, 0);
    }

    return false;
  },

  /** Próxima temporada (pelo número) dentro da série aberta. */
  seasonAfter: function (season) {
    var seasons = (this.detail && this.detail.seasons) || [];
    for (var i = 0; i < seasons.length; i++) {
      if (seasons[i].number === season.number) {
        return i + 1 < seasons.length ? seasons[i + 1] : null;
      }
    }
    return null;
  },

  /** Marca a aba da temporada e redesenha os episódios na tela de detalhe. */
  showSeason: function (season) {
    var tabs = $('seasonTabs');
    var buttons = tabs.getElementsByTagName('button');
    var seasons = (this.detail && this.detail.seasons) || [];
    for (var i = 0; i < buttons.length; i++) {
      if (seasons[i] && seasons[i].number === season.number) buttons[i].classList.add('active');
      else buttons[i].classList.remove('active');
    }
    this.renderEpisodes(season);
  },

  /** Anterior/Próximo com o vídeo rodando: canal, filme ou episódio. */
  stepPlayback: function (delta) {
    if (this.demoMode) {
      this.playDemo(this.demoIndex + delta);
      return;
    }
    if (this.playingSeason) {
      var eps = this.playingSeason.episodes || [];
      var i = this.playingEpIndex + delta;
      if (i < 0 || i >= eps.length) return;
      this.playEpisode(eps[i], this.playingSeason, i);
      return;
    }

    var entry = this.playing;
    if (!entry) return;

    var index = -1;
    for (var k = 0; k < this.currentList.length; k++) {
      if (this.currentList[k].id === entry.id) { index = k; break; }
    }
    if (index < 0) return;

    var next = index + delta;
    if (next < 0 || next >= this.currentList.length) return;

    var target = this.currentList[next];
    this.selected = target;

    var page = Math.floor(next / PAGE_SIZE);
    if (page !== this.page) {
      this.page = page;
      this.renderItems(this.currentList, true, true);
    }
    this.markSelected();
    this.updateStepButtons();
    this.playEntry(target);
  },

  updatePlayerNav: function () {
    var prev = $('btnPrevPlay');
    var next = $('btnNextPlay');
    if (!prev || !next) return;

    var hasPrev = false;
    var hasNext = false;

    if (this.demoMode) {
      hasPrev = this.demoIndex > 0;
      hasNext = this.demoIndex >= 0 && this.demoIndex < DEMO_ITEMS.length - 1;
      prev.disabled = !hasPrev;
      next.disabled = !hasNext;
      toggle(prev.parentNode, true);
      return;
    }

    if (this.playingSeason) {
      var eps = this.playingSeason.episodes || [];
      hasPrev = this.playingEpIndex > 0;
      hasNext = this.playingEpIndex >= 0 && this.playingEpIndex < eps.length - 1;
    } else if (this.playing) {
      var index = -1;
      for (var i = 0; i < this.currentList.length; i++) {
        if (this.currentList[i].id === this.playing.id) { index = i; break; }
      }
      hasPrev = index > 0;
      hasNext = index >= 0 && index < this.currentList.length - 1;
    }

    prev.disabled = !hasPrev;
    next.disabled = !hasNext;
    toggle(prev.parentNode, !!(this.playing || this.playingSeason));
  },

  keepPlayerFocus: function (id) {
    setTimeout(function () {
      var button = $(id);
      if (button && !button.disabled) {
        try { button.focus(); } catch (e) { /* ignora */ }
      }
    }, 220);
  },

  closePlayer: function () {
    var fromDetail = !!(this.playingSeason && this.detail);
    var fromDemo = this.demoMode;
    Player.close();
    this.playing = null;
    this.playingSeason = null;
    this.playingEpIndex = -1;

    if (fromDemo) {
      this.demoMode = false;
      this.demoIndex = -1;
      this.showLogin();
      return;
    }

    if (fromDetail) {
      Screens.show('screen-detail');
      setTimeout(function () {
        var first = document.querySelector('#episodes .episode');
        if (first) { try { first.focus(); } catch (e) { /* ignora */ } }
      }, 40);
    } else {
      this.goHome();
    }
  },

  /* ============================================================ ajustes */

  bindSettings: function () {
    var self = this;
    $('btnBackDetail').addEventListener('click', function () { self.goHome(); });
    $('btnBackSettings').addEventListener('click', function () { self.openMenu('settings'); });
    $('btnPrevSerie').addEventListener('click', function () { self.stepDetail(-1); });
    $('btnNextSerie').addEventListener('click', function () { self.stepDetail(1); });

    $('setSwitch').addEventListener('click', function () {
      self.showLogin();
    });

    $('setRefresh').addEventListener('click', function () {
      self.reloadContent();
      self.goHome();
    });

    $('setSort').addEventListener('click', function () {
      var next = Store.sortMode() === 'az' ? 'server' : 'az';
      Store.setSortMode(next);
      self.itemCache = {};
      self.cacheOrder = [];
      self.updateSortCard();
      self.setSection(self.section);
      toast(next === 'az' ? 'Listas em ordem alfabética (A–Z).' : 'Listas na ordem do servidor.');
    });

    $('setClearFav').addEventListener('click', function () {
      Store.clearFavorites();
      self.renderCats(self.catCache[self.section] || []);
      toast('Favoritos apagados.');
    });

    $('setClearHist').addEventListener('click', function () {
      Store.clearRecents();
      self.renderCats(self.catCache[self.section] || []);
      toast('Histórico apagado.');
    });

    $('setTerms').addEventListener('click', function () {
      Screens.show('screen-terms');
      Focus.first($('screen-terms'));
    });

    $('setAbout').addEventListener('click', function () {
      self.openInfo('Sobre o Raptor', self.aboutHtml());
    });

    $('setPrivacy').addEventListener('click', function () {
      self.openInfo('Privacidade', self.privacyHtml());
    });

    $('btnInfoClose').addEventListener('click', function () {
      self.closeInfo();
    });

    $('setLogout').addEventListener('click', function () {
      Store.clearSession();
      self.session = null;
      self.source = null;
      self.showLogin();
    });
  },

  /** Janela simples de informação (Sobre / Privacidade). */
  openInfo: function (title, html) {
    this.infoReturn = document.activeElement;
    $('infoTitle').textContent = title;
    $('infoBody').innerHTML = html;
    $('infoModal').classList.remove('hidden');
    setTimeout(function () {
      try { $('btnInfoClose').focus(); } catch (e) { /* ignora */ }
    }, 30);
  },

  closeInfo: function () {
    $('infoModal').classList.add('hidden');
    var back = this.infoReturn;
    if (back) {
      setTimeout(function () {
        try { back.focus(); } catch (e) { /* ignora */ }
      }, 30);
    }
  },

  aboutHtml: function () {
    var code = this.code || Store.cachedCode() || '—';
    return '<p><b>Raptor Player</b> — VIDEO PLAYER para TV.</p>' +
      '<p>Versão: <b>' + APP_VERSION + '</b><br>' +
      'Aparelho: <b>' + esc(Device.modelName()) + '</b><br>' +
      'Código: <b>' + esc(code) + '</b></p>' +
      '<p>Ativação e gerenciamento: <b>raptor-player.netlify.app</b></p>';
  },

  privacyHtml: function () {
    return '<p>O Raptor Player guarda apenas no próprio aparelho:</p>' +
      '<p>• o código de identificação da TV;<br>' +
      '• as listas que você cadastrou;<br>' +
      '• favoritos e itens vistos recentemente;<br>' +
      '• o aceite dos termos de uso.</p>' +
      '<p>Nenhum dado é enviado a terceiros. A ativação consulta apenas o site oficial para verificar se este aparelho foi liberado.</p>';
  },

  openSettings: function () {
    var self = this;
    this.stopPreview();
    this.epgToken++;
    Screens.show('screen-settings');

    var name = this.session ? sessionName(this.session) : '—';
    var mode = this.session ? (this.session.mode === 'M3U' ? 'M3U' : 'XTREAM') : '—';

    $('setSub').textContent = name;
    $('setMode').textContent = mode;
    this.updateSortCard();

    var listLines = [];
    if (this.session) {
      listLines.push('Lista: <b>' + esc(name) + '</b>');
      if (this.session.mode === 'M3U') {
        listLines.push('Tipo: <b>M3U</b>');
      } else {
        listLines.push('Servidor: <b>' + esc(normalizeBase(this.session.baseUrl)) + '</b>');
        listLines.push('Usuário: <b>' + esc(this.session.username || '—') + '</b>');
      }
    }
    $('activeList').innerHTML = listLines.length ? listLines.join('<br>') : 'Nenhuma lista ativa.';

    $('deviceInfo').innerHTML = this.deviceHtml();

    if (!this.code) {
      var self2 = this;
      Device.code().then(function (code) {
        self2.code = code;
        if (!$('screen-settings').classList.contains('hidden')) {
          $('deviceInfo').innerHTML = self2.deviceHtml();
        }
      });
    }

    $('acctInfo').textContent = 'Consultando…';
    if (!this.source || !this.source.account) {
      $('acctInfo').textContent = 'Lista M3U (sem dados de conta).';
    } else {
      this.source.account().then(function (info) {
        if (!info) {
          $('acctInfo').textContent = 'Não foi possível consultar a conta.';
          return;
        }
        var lines = [];
        if (info.username) lines.push('Usuário: <b>' + esc(info.username) + '</b>');
        if (info.status) lines.push('Status: <b>' + esc(info.status) + '</b>');
        if (info.expiresAt) lines.push('Vence em: <b>' + esc(formatExpiry(info.expiresAt)) + '</b>');
        if (info.maxConnections) lines.push('Conexões: <b>' + esc(info.activeConnections || '0') + ' / ' + esc(info.maxConnections) + '</b>');
        $('acctInfo').innerHTML = lines.length ? lines.join('<br>') : 'Sem dados.';
      });
    }

    setTimeout(function () {
      var first = $('setSwitch') || $('screen-settings').querySelector('.focusable');
      if (first) { try { first.focus(); } catch (e) { /* ignora */ } }
    }, 40);
  },

  deviceHtml: function () {
    return 'Código: <b>' + esc(this.code || Store.cachedCode() || '—') + '</b><br>' +
      'Modelo: <b>' + esc(Device.modelName()) + '</b><br>' +
      'Versão: <b>' + APP_VERSION + '</b>';
  },

  updateSortCard: function () {
    var az = Store.sortMode() === 'az';
    var state = $('sortState');
    if (state) state.textContent = az ? 'A–Z (alfabética)' : 'Ordem do servidor';
    var card = $('setSort');
    if (card) card.setAttribute('data-mode', az ? 'az' : 'server');
  }
};

function formatExpiry(value) {
  var numeric = parseInt(value, 10);
  if (!numeric || numeric <= 0) return 'ilimitado';
  var date = new Date(numeric * 1000);
  return pad2(date.getDate()) + '/' + pad2(date.getMonth() + 1) + '/' + date.getFullYear();
}

/* =============================================================== PLAYER */

var Player = {

  video: null,
  hls: null,
  hideTimer: null,
  currentUrl: null,
  currentTitle: '',
  isLive: false,
  tryingHls: false,
  loadTimer: null,
  started: false,
  wantPlay: false,
  autoPlayTries: 0,
  autoPlayTimer: null,
  playPending: false,
  playPendingTimer: null,
  autoRetries: 0,
  attempt: 0,
  lastProgress: -1,
  lastFrames: -1,
  framesSeen: false,
  liveTicks: 0,

  resumeKey: null,
  resumePending: 0,
  resumeApplied: false,
  resumeRetryTimers: [],
  lastSaveAt: 0,

  /** Chave estável de retomada (id do item), guardada por item — não pela URL. */
  resumeKeyFor: function (key) {
    return 'raptor.resume.' + String(key || '');
  },
  getResume: function (key) {
    if (!key) return 0;
    try {
      var v = parseInt(localStorage.getItem(this.resumeKeyFor(key)), 10);
      return isFinite(v) && v > 0 ? v : 0;
    } catch (e) { return 0; }
  },
  saveResume: function (key, pos) {
    if (!key || !pos || pos < 5000) return; // ignora início e posições inválidas
    try { localStorage.setItem(this.resumeKeyFor(key), String(Math.floor(pos))); } catch (e) { /* ignora */ }
  },
  clearResume: function (key) {
    if (!key) return;
    try { localStorage.removeItem(this.resumeKeyFor(key)); } catch (e) { /* ignora */ }
  },

  /**
   * Tenta aplicar a posição salva. O HLS da LG costuma sobrescrever o
   * currentTime quando os fragmentos chegam, então tentamos de novo no
   * 'playing' e após 1 s e 2,5 s — até o seek "grudar".
   */
  applyResume: function () {
    var self = this;
    if (this.isLive || !this.video || !this.resumePending || this.resumeApplied) return;
    var target = this.resumePending / 1000; // ms -> s
    var dur = this.video.duration;
    if (!isFinite(dur) || dur <= 0 || target >= dur - 2) return;
    try {
      var before = this.video.currentTime;
      this.video.currentTime = target;
      if (Math.abs(this.video.currentTime - target) < 3) {
        this.resumePending = 0;
        this.resumeApplied = true;
        return;
      }
      // Não grudou: o HLS ainda está montando o buffer. Tenta de novo.
    } catch (e) { /* ignora */ }
    if (!this.resumeRetryTimers) this.resumeRetryTimers = [];
    var delay = this.resumeRetryTimers.length === 0 ? 1000 : 1500;
    if (this.resumeRetryTimers.length < 3) {
      this.resumeRetryTimers.push(setTimeout(function () {
        self.applyResume();
      }, delay));
    }
  },
  clearResumeTimers: function () {
    if (!this.resumeRetryTimers) return;
    for (var i = 0; i < this.resumeRetryTimers.length; i++) clearTimeout(this.resumeRetryTimers[i]);
    this.resumeRetryTimers = [];
  },

  /** Liga os eventos do <video> uma única vez. */
  bindVideo: function () {
    var self = this;
    this.video = $('video');

    this.video.addEventListener('error', function () {
      if (!App.isPlayerOpen() || !self.currentUrl) return;
      self.onError();
    }, false);

    // Alguns modelos da LG só começam a tocar se pedirmos play() de novo
    // quando os primeiros dados chegam. Sem isso o vídeo fica parado.
    this.video.addEventListener('loadeddata', function () { self.onReady(); }, false);
    this.video.addEventListener('canplay', function () { self.onReady(); }, false);
    this.video.addEventListener('playing', function () {
      self.started = true;
      self.hideLoading();
      // Não apaga o vigilante do ao vivo: imagem pode congelar com o
      // relógio ainda andando.
      self.clearLoadWatchdog();
      self.scheduleHide();
    }, false);
    this.video.addEventListener('waiting', function () {
      if (!self.started) self.showLoading();
    }, false);

    this.video.addEventListener('timeupdate', function () { self.onTime(); }, false);
    this.video.addEventListener('loadedmetadata', function () {
      if (!self.isLive && self.resumePending > 5000) self.applyResume();
      self.onTime();
    }, false);
    this.video.addEventListener('playing', function () {
      // O HLS da LG pode ter resetado o currentTime ao carregar os fragmentos:
      // reaplica a retomada quando o vídeo realmente começa.
      if (!self.isLive && self.resumePending > 5000) self.applyResume();
    }, false);
    this.video.addEventListener('ended', function () {
      // Mesmo padrão do base.apk: transmissão que termina volta com a URL exata.
      if (self.isLive && self.wantPlay) {
        self.reconnect(false, true);
        return;
      }
      // Série emenda o próximo episódio; se não houver, só mostra os controles.
      if (App.onPlaybackEnded && App.onPlaybackEnded()) return;
      self.showOverlay();
    }, false);
    this.video.addEventListener('click', function () { self.toggleOverlay(); }, false);
  },

  open: function (url, title, isLive, resumeKey) {
    if (!this.video) this.bindVideo();

    this.clearResumeTimers();
    this.resumeKey = isLive ? null : (resumeKey || null);
    this.resumePending = this.resumeKey ? this.getResume(this.resumeKey) : 0;
    this.resumeApplied = false;
    this.lastSaveAt = 0;

    Screens.show('screen-player');
    hide($('playerError'));
    hide($('playerOverlay'));

    this.currentTitle = title || '';
    $('playerTitle').textContent = this.currentTitle;
    var badge = $('playerBadge');
    badge.textContent = isLive ? 'AO VIVO' : 'VÍDEO';
    badge.className = 'player-badge' + (isLive ? '' : ' vod');
    toggle($('progress'), !isLive);

    // Canais ao vivo usam hls.js desde a abertura: o HLS nativo da LG
    // congela a imagem com o relógio ainda andando neste modelo.
    var usarHls = isLive && !!(window.Hls && Hls.isSupported());
    this.currentUrl = url;
    this.isLive = isLive;
    this.tryingHls = usarHls;
    this.started = false;
    this.wantPlay = true;
    this.autoPlayTries = 0;
    this.autoRetries = 0;
    this.framesSeen = false;
    this.settlePlay();
    if (this.autoPlayTimer) {
      clearTimeout(this.autoPlayTimer);
      this.autoPlayTimer = null;
    }
    this.clearWatchdog();

    this.destroyHls();
    var video = this.video;
    try {
      video.pause();
      video.removeAttribute('src');
      video.load();
    } catch (e) { /* ignora */ }

    this.showOverlay();
    this.showLoading();

    if (usarHls) {
      this.startHls(url);
    } else {
      video.src = url;
      this.tryPlay();
    }
    // Sem vigilante de quadros: consultar getVideoPlaybackQuality() a cada
    // 10 s engasga a saída neste webOS. O watchdog de carregamento continua.
    this.armWatchdog();

    setTimeout(function () {
      var button = $('btnPlay');
      if (button) { try { button.focus(); } catch (e) { /* ignora */ } }
    }, 60);
  },

  /** Pede o play e, se a TV recusar, tenta de novo sozinho em instantes. */
  /** Libera o sinal de "play em andamento" (inclusive em caso de erro). */
  settlePlay: function () {
    if (this.playPendingTimer) {
      clearTimeout(this.playPendingTimer);
      this.playPendingTimer = null;
    }
    this.playPending = false;
  },

  tryPlay: function () {
    var self = this;
    if (!this.video || !this.currentUrl) return;
    // Nunca deixe duas chamadas play() disputarem o mesmo video: isso
    // trava a decodificacao em alguns modelos da LG.
    if (this.playPending) return;
    if (!this.video.paused) { this.onStarted(); return; }
    this.playPending = true;
    // Em alguns modelos a promise do play() nunca resolve (nem rejeita)
    // quando o video falha. Esse timer impede que o travamento fique preso.
    this.playPendingTimer = setTimeout(function () {
      self.settlePlay();
    }, 8000);
    var started;
    try {
      started = this.video.play();
    } catch (e) {
      this.settlePlay();
      this.scheduleAutoPlay();
      return;
    }
    if (started && started.then) {
      started.then(function () {
        self.settlePlay();
        self.onStarted();
      }, function () {
        // Autoplay recusado: mantem os controles e insiste sem o usuario.
        self.settlePlay();
        self.showOverlay();
        self.scheduleAutoPlay();
      });
    } else {
      this.settlePlay();
      this.onStarted();
    }
  },

  /** Play aceito: cancela as novas tentativas e libera o watchdog. */
  onStarted: function () {
    if (this.autoPlayTimer) {
      clearTimeout(this.autoPlayTimer);
      this.autoPlayTimer = null;
    }
    this.started = true;
    this.autoPlayTries = 0;
    this.hideLoading();
    this.clearLoadWatchdog();
    this.scheduleHide();
  },

  /** Repete o play algumas vezes: alguns modelos so tocam apos os dados. */
  scheduleAutoPlay: function () {
    var self = this;
    if (!this.wantPlay || !this.currentUrl || this.autoPlayTimer) return;
    this.autoPlayTries = this.autoPlayTries || 0;
    if (this.autoPlayTries >= 8) return;
    var delay = 700 + this.autoPlayTries * 500;
    this.autoPlayTries += 1;
    this.autoPlayTimer = setTimeout(function () {
      self.autoPlayTimer = null;
      if (!self.wantPlay || !self.currentUrl || !App.isPlayerOpen()) return;
      if (self.video && self.video.paused) self.tryPlay();
    }, delay);
  },

  /** Chegaram dados suficientes: se ainda estiver parado, insiste no play. */
  onReady: function () {
    if (!this.currentUrl) return;
    if (!this.started) this.hideLoading();
    if (this.wantPlay && this.video && this.video.paused) this.tryPlay();
  },

  /**
   * Tela preta nunca mais: se o vídeo não trouxe imagem, reconecta sozinho
   * (o mesmo endereço costuma abrir na hora na tentativa seguinte) e, se
   * ainda assim não vier nada, avisa com o botão "Tentar de novo".
   */
  armWatchdog: function () {
    var self = this;
    this.clearLoadWatchdog();
    this.loadTimer = setTimeout(function () {
      self.loadTimer = null;
      if (!App.isPlayerOpen() || !self.currentUrl) return;
      var video = self.video;
      if (!video) return;

      if (video.readyState >= 2) {
        // Tem dados: só não começou (play recusado ou travado).
        if (self.wantPlay && video.paused) self.tryPlay();
        return;
      }

      if (self.autoRetries < 3) {
        self.autoRetries += 1;
        self.reconnect();
        return;
      }

      self.showError('O servidor demorou para responder. Toque em "Tentar de novo".');
    }, 15000);
  },

  /**
   * Recria o <video>. Trocar só o src não resolve quando o decoder da LG
   * congela: o elemento continua com o mesmo pipeline preso.
   */
  rebuildVideo: function () {
    var old = this.video || $('video');
    if (!old || !old.parentNode) {
      this.video = null;
      this.bindVideo();
      return;
    }
    var fresh = old.cloneNode(false);
    fresh.removeAttribute('src');
    old.parentNode.replaceChild(fresh, old);
    this.video = null;
    this.bindVideo();
  },

  /** Recarrega o mesmo endereço mantendo o título e o tipo (ao vivo/vídeo). */
  reconnect: function (forceBust, rebuild) {
    this.destroyHls();
    if (rebuild) this.rebuildVideo();
    var video = this.video;
    if (!video || !this.currentUrl) return;

    var usarHls = this.isLive && !!(window.Hls && Hls.isSupported());
    this.started = false;
    this.tryingHls = usarHls;
    this.framesSeen = false;
    this.settlePlay();
    this.autoPlayTries = 0;
    if (this.autoPlayTimer) {
      clearTimeout(this.autoPlayTimer);
      this.autoPlayTimer = null;
    }
    try {
      video.pause();
      video.removeAttribute('src');
      video.load();
    } catch (e) { /* ignora */ }

    // No caminho hls.js a URL fica exata, como no base.apk. O sufixo r= fica
    // só para filmes/séries e para o fallback nativo quando trava (forceBust).
    var url = this.currentUrl;
    if (!usarHls && (!this.isLive || forceBust)) {
      url += (url.indexOf('?') < 0 ? '?' : '&') + 'r=' + Date.now();
    }

    this.showLoading('Conectando de novo…');
    if (usarHls) {
      this.startHls(url);
    } else {
      video.src = url;
      this.tryPlay();
    }
    this.armWatchdog();
  },

  /**
   * Desativado: a consulta periódica de quadros congelava a saída nesta TV.
   * Mantido só como referência; não é mais chamado em open/reconnect/hls.
   * Canais ao vivo: detecta relógio OU quadros parados e reconecta recriando
   * o <video>. O contador de quadros pega o caso em que a imagem congela mas
   * o relógio continua andando.
   */
  armProgressWatchdog: function () {
    var self = this;
    if (this.progressTimer) {
      clearInterval(this.progressTimer);
      this.progressTimer = null;
    }
    if (!this.isLive) return;
    this.lastProgress = -1;
    this.lastFrames = -1;
    this.liveTicks = 0;
    this.stallTicks = 0;
    this.progressTimer = setInterval(function () {
      if (!App.isPlayerOpen() || !self.isLive || !self.currentUrl || !self.video) return;
      var video = self.video;
      if (video.paused || video.readyState < 2) return;
      self.liveTicks += 1;

      var t = video.currentTime;
      var quality = video.getVideoPlaybackQuality ? video.getVideoPlaybackQuality() : null;
      var frames = quality && typeof quality.totalVideoFrames === 'number'
        ? quality.totalVideoFrames
        : (typeof video.webkitDecodedFrameCount === 'number'
          ? video.webkitDecodedFrameCount : -1);
      if (frames > 0) self.framesSeen = true;

      // A imagem pode congelar com o relógio andando. Com hls.js este modelo
      // informa quadros decodificados, então eles mandam; sem eles, usamos o
      // relógio. Não existe reconexão preventiva: só reconecta com prova real
      // de parada, para o canal não cortar enquanto está tocando.
      var usaQuadros = self.framesSeen && frames > 0 && self.lastFrames > 0;
      var parou = usaQuadros
        ? frames <= self.lastFrames
        : self.lastProgress >= 0 && t <= self.lastProgress + 0.5;

      if (parou) self.stallTicks += 1;
      else self.stallTicks = 0;
      self.lastProgress = t;
      self.lastFrames = frames;

      if (self.stallTicks >= 2) {
        self.stallTicks = 0;
        self.lastProgress = -1;
        self.lastFrames = -1;
        self.liveTicks = 0;
        // Recria o <video>: nesse caso trocar só o src não destrava o decoder.
        self.reconnect(true, true);
      }
    }, 10000);
  },

  clearLoadWatchdog: function () {
    if (this.loadTimer) {
      clearTimeout(this.loadTimer);
      this.loadTimer = null;
    }
  },

  clearProgressWatchdog: function () {
    if (this.progressTimer) {
      clearInterval(this.progressTimer);
      this.progressTimer = null;
    }
  },

  clearWatchdog: function () {
    this.clearLoadWatchdog();
    this.clearProgressWatchdog();
  },

  showLoading: function (text) {
    $('playerLoadingText').textContent = text || 'Carregando…';
    show($('playerLoading'));
  },

  hideLoading: function () {
    hide($('playerLoading'));
  },

  /** Tenta abrir o mesmo endereço de novo (botão do aviso de erro). */
  retry: function () {
    if (!this.currentUrl) return;
    this.open(this.currentUrl, this.currentTitle, this.isLive);
  },

  onError: function () {
    this.settlePlay();
    // Com hls.js ativo, quem trata falha é o Hls.Events.ERROR.
    if (this.hls) return;
    if (this.tryingHls || !this.currentUrl) {
      this.showError('Verifique se o link ainda está disponível.');
      return;
    }
    if (window.Hls && Hls.isSupported()) {
      this.tryingHls = true;
      this.startHls(this.currentUrl);
    } else {
      this.showError('Este formato não é suportado nesta TV.');
    }
  },

  startHls: function (url) {
    var self = this;
    this.destroyHls();

    var hls = new Hls({ enableWorker: false, lowLatencyMode: false });
    this.hls = hls;

    hls.on(Hls.Events.ERROR, function (event, data) {
      if (data && data.fatal) {
        self.showError('Não foi possível abrir este vídeo.');
      }
    });

    hls.on(Hls.Events.MANIFEST_PARSED, function () {
      self.tryPlay();
      self.armWatchdog();
    });

    hls.loadSource(url);
    hls.attachMedia(this.video);
  },

  destroyHls: function () {
    if (this.hls) {
      try { this.hls.destroy(); } catch (e) { /* ignora */ }
      this.hls = null;
    }
  },

  showError: function (message) {
    this.settlePlay();
    this.clearWatchdog();
    this.hideLoading();
    hide($('playerOverlay'));
    $('playerErrorSub').textContent = message || '';
    show($('playerError'));
    setTimeout(function () {
      var button = $('btnRetryPlay');
      if (button) { try { button.focus(); } catch (e) { /* ignora */ } }
    }, 10);
  },

  play: function () {
    if (!this.video) return;
    this.wantPlay = true;
    this.tryPlay();
    this.updatePlayButton();
    this.scheduleHide();
  },

  pause: function () {
    if (!this.video) return;
    this.wantPlay = false;
    this.video.pause();
    this.updatePlayButton();
    this.showOverlay();
  },

  toggle: function () {
    if (!this.video) return;
    if (this.video.paused) this.play(); else this.pause();
  },

  updatePlayButton: function () {
    var button = $('btnPlay');
    if (!button || !this.video) return;
    button.textContent = this.video.paused ? '▶' : '❚❚';
  },

  seek: function (delta) {
    if (!this.video || this.isLive) return;
    var target = this.video.currentTime + delta;
    if (target < 0) target = 0;
    if (isFinite(this.video.duration) && target > this.video.duration) target = this.video.duration;
    this.video.currentTime = target;
    this.onTime();
    this.showOverlay();
  },

  /** Clique na barra: pula direto para a posicao tocada. */
  seekToRatio: function (ratio) {
    if (!this.video || this.isLive) return;
    var total = this.video.duration;
    if (!isFinite(total) || total <= 0) return;
    if (ratio < 0) ratio = 0;
    if (ratio > 1) ratio = 1;
    this.video.currentTime = total * ratio;
    this.onTime();
    this.showOverlay();
    this.scheduleHide();
  },

  onTime: function () {
    if (!this.video || this.isLive) return;
    var duration = this.video.duration;
    var now = this.video.currentTime || 0;
    // Salva a posição de filme/série a cada ~10 s para retomar depois.
    var nowMs = Date.now();
    if (this.resumeKey && nowMs - this.lastSaveAt > 10000 && now > 5) {
      this.lastSaveAt = nowMs;
      this.saveResume(this.resumeKey, now * 1000);
    }
    $('timeNow').textContent = fmtTime(now);
    $('timeEnd').textContent = isFinite(duration) ? fmtTime(duration) : '--:--';
    var percent = isFinite(duration) && duration > 0 ? (now / duration) * 100 : 0;
    $('progressFill').style.width = percent + '%';
  },

  showOverlay: function () {
    show($('playerOverlay'));
    this.updatePlayButton();
    if (this.hideTimer) clearTimeout(this.hideTimer);
  },

  scheduleHide: function () {
    var self = this;
    if (this.hideTimer) clearTimeout(this.hideTimer);
    this.hideTimer = setTimeout(function () {
      if (self.video && !self.video.paused) hide($('playerOverlay'));
    }, 4500);
  },

  toggleOverlay: function () {
    var overlay = $('playerOverlay');
    if (overlay.classList.contains('hidden')) this.showOverlay();
    else hide(overlay);
  },

  close: function () {
    // Salva a posição final antes de limpar o vídeo (filmes/séries).
    if (this.resumeKey && this.video && !this.isLive) {
      var pos = this.video.currentTime * 1000;
      if (pos > 5000) this.saveResume(this.resumeKey, pos);
    }
    this.clearResumeTimers();
    this.resumeKey = null;
    this.resumePending = 0;
    this.resumeApplied = false;

    this.clearWatchdog();
    this.hideLoading();
    if (this.autoPlayTimer) {
      clearTimeout(this.autoPlayTimer);
      this.autoPlayTimer = null;
    }
    if (this.hideTimer) {
      clearTimeout(this.hideTimer);
      this.hideTimer = null;
    }
    this.settlePlay();
    this.started = false;
    this.wantPlay = false;
    this.destroyHls();
    if (this.video) {
      try {
        this.video.pause();
        this.video.removeAttribute('src');
        this.video.load();
      } catch (e) { /* ignora */ }
    }
    hide($('playerOverlay'));
    hide($('playerError'));
    this.currentUrl = null;
  }
};

/* ========================================================== inicialização */

document.addEventListener('DOMContentLoaded', function () {
  Player.bindVideo();
  $('btnPlay').addEventListener('click', function () { Player.toggle(); });
  $('btnRetryPlay').addEventListener('click', function () { Player.retry(); });
  // A barra de tempo é apenas informativa: sem seek por clique ou por botões.
  App.init();
});
