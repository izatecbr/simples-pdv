// Área de trabalho do Simples PDV: papel de parede com os atalhos principais (duplo clique abre), as janelas dos módulos
// (abrem maximizadas; restaurar volta ao tamanho delas, no centro) e a barra de tarefas embaixo (Iniciar, um botão por
// janela aberta, empresa e relógio). O Iniciar tem todos os programas por grupo, a empresa, o tema e Sair. Sem admin, só os
// programas marcados com todos: true. Cada módulo se registra aqui com registrar(id, abrir)
window.Iza = window.Iza || {}

// recurso que existe só no IzaPay (a versão completa): o aviso com os contatos da IzaTec
Iza.indisponivel = function (recurso) {
  Ext.Msg.show({
    title: 'Não disponível nesta versão',
    icon: Ext.Msg.INFO,
    buttons: Ext.Msg.OK,
    maxWidth: 460,
    msg: '<b>' + Iza.fmt.html(recurso) + '</b> não está disponível no Simples PDV.<br><br>'
      + 'Fale com o time de desenvolvimento da <b>IzaTec</b>: a gente implanta no IzaPay, a versão completa, '
      + 'ou ajuda no seu projeto.<br><br>'
      + 'E-mail: <a href="mailto:equipe@iza.tec.br">equipe@iza.tec.br</a><br>'
      + 'WhatsApp: <a href="https://wa.me/5511958940362" target="_blank" rel="noopener">(11) 95894-0362</a><br>'
      + 'Site: <a href="https://www.izapay.com.br" target="_blank" rel="noopener">www.izapay.com.br</a>',
  })
}

Iza.desktop = (function () {
  var area = null
  var tarefas = null
  var menuIniciar = null

  // id do módulo -> função que abre a janela dele
  var telas = {}

  // os programas no menu Iniciar, por grupo (na ordem). atalho = também na área de trabalho; todos = o não admin também vê
  var PROGRAMAS = [
    { id: 'compras', grupo: 'Aquisição', titulo: 'Notas de compra', icone: 'notas', dica: 'Importa o XML, confere e conclui (atualiza o estoque)', atalho: true, todos: true },
    { id: 'mercadorias', grupo: 'Aquisição', titulo: 'Mercadorias', icone: 'avulsas', dica: 'O item como o fornecedor vende, o estoque e o vínculo com o produto', atalho: true },
    { id: 'transferencias', grupo: 'Aquisição', titulo: 'Transferências', icone: 'transferencias', dica: 'O histórico do que saiu do depósito para a loja', atalho: true, todos: true },
    { id: 'pdv', grupo: 'Comercialização', titulo: 'Autoatendimento', icone: 'pdv', dica: 'A tela em que o cliente passa os produtos e paga', atalho: true, todos: true },
    { id: 'vendas', grupo: 'Comercialização', titulo: 'Vendas', icone: 'movimentacoes', dica: 'As vendas e a situação da nota de cada uma', atalho: true },
    { id: 'maquininha', grupo: 'Comercialização', titulo: 'Maquininha', icone: 'maquininha', dica: 'As operações no PayGo: cobrança avulsa, cancelamento e o menu administrativo' },
    { id: 'desempenho', grupo: 'Comercialização', titulo: 'Desempenho', icone: 'performance', dica: 'As vendas mês a mês, os mais vendidos e quanto dura o estoque', atalho: true },
    { id: 'produtos', grupo: 'Comercialização', titulo: 'Produtos', icone: 'produtos', dica: 'O que a loja vende: preço, SKU e fiscal', atalho: true, todos: true },
    { id: 'empresa', grupo: 'Sistema', titulo: 'Empresa', icone: 'empresa', dica: 'Os dados da empresa (o destinatário das notas) e os usuários', atalho: true },
    { id: 'sobre', grupo: 'Sistema', titulo: 'Sobre o Simples PDV', icone: 'sobre', dica: 'Versão e licença', todos: true },
  ]
  var admin = false
  var visiveis = function () { return PROGRAMAS.filter(function (p) { return admin || p.todos }) }

  // ícones 48x48 em SVG (nenhum arquivo de imagem)
  var ICONES = {
    maquininha: '<svg viewBox="0 0 48 48"><rect x="12" y="4" width="24" height="40" rx="4" fill="#2e343b"/><rect x="16" y="9" width="16" height="11" rx="1" fill="#5fd38a"/>'
      + '<path d="M17 26h4M22 26h4M27 26h4M17 31h4M22 31h4M27 31h4" stroke="#c9ced4" stroke-width="3"/><path d="M17 37h4" stroke="#d9541e" stroke-width="3"/><path d="M27 37h4" stroke="#3aa856" stroke-width="3"/></svg>',
    pdv: '<svg viewBox="0 0 48 48"><rect x="6" y="26" width="36" height="16" rx="3" fill="#5b6470"/><rect x="10" y="30" width="28" height="3" rx="1" fill="#2e343b"/>'
      + '<rect x="12" y="6" width="24" height="18" rx="2" fill="#2e343b"/><rect x="15" y="9" width="18" height="12" fill="#5fd38a"/>'
      + '<path d="M18 15h7M18 18h11" stroke="#1d6b3a" stroke-width="2"/><rect x="21" y="24" width="6" height="3" fill="#5b6470"/>'
      + '<circle cx="14" cy="37" r="1.6" fill="#c9ced4"/><circle cx="20" cy="37" r="1.6" fill="#c9ced4"/><circle cx="26" cy="37" r="1.6" fill="#c9ced4"/><rect x="31" y="35.5" width="7" height="3" rx="1" fill="#e9b45a"/></svg>',
    clientes: '<svg viewBox="0 0 48 48"><circle cx="31" cy="16" r="7" fill="#9cc0ee"/><path d="M19 40c1-9 6-13 12-13s11 4 12 13z" fill="#5f8fd8"/>'
      + '<circle cx="18" cy="18" r="8" fill="#f2c79a"/><path d="M4 42c1-10 7-15 14-15s13 5 14 15z" fill="#3d7bd9"/></svg>',
    fornecedores: '<svg viewBox="0 0 48 48"><rect x="3" y="14" width="27" height="20" rx="2" fill="#e9b45a"/><path d="M30 20h8l6 7v7H30z" fill="#3d7bd9"/>'
      + '<path d="M33 22h4l4 5h-8z" fill="#cfe2fb"/><circle cx="12" cy="36" r="4.5" fill="#2e343b"/><circle cx="12" cy="36" r="1.8" fill="#c9ced4"/>'
      + '<circle cx="36" cy="36" r="4.5" fill="#2e343b"/><circle cx="36" cy="36" r="1.8" fill="#c9ced4"/></svg>',
    notas: '<svg viewBox="0 0 48 48"><path d="M10 4h20l8 8v32H10z" fill="#fff" stroke="#7a8594" stroke-width="2"/><path d="M30 4v8h8" fill="#dfe4ea" stroke="#7a8594" stroke-width="2"/>'
      + '<path d="M15 20h18M15 26h18M15 32h12" stroke="#3d7bd9" stroke-width="2.5"/><circle cx="35" cy="37" r="8" fill="#3aa856"/><path d="M31 37l3 3 5-6" fill="none" stroke="#fff" stroke-width="2.5"/></svg>',
    avulsas: '<svg viewBox="0 0 48 48"><path d="M22 6l16 8v20l-16 8-16-8V14z" fill="#e9b45a"/><path d="M22 6l16 8-16 8-16-8z" fill="#f6d28c"/><path d="M22 22v20L6 34V14z" fill="#d59a3c"/>'
      + '<circle cx="36" cy="36" r="9" fill="#3aa856"/><path d="M36 31v10M31 36h10" stroke="#fff" stroke-width="3"/></svg>',
    transferencias: '<svg viewBox="0 0 48 48"><rect x="4" y="8" width="16" height="14" rx="2" fill="#d59a3c"/><rect x="28" y="26" width="16" height="14" rx="2" fill="#e9b45a"/>'
      + '<path d="M22 13h14l-4-4M36 13l-4 4" fill="none" stroke="#3d7bd9" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>'
      + '<path d="M26 35H12l4-4M12 35l4 4" fill="none" stroke="#3aa856" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/></svg>',
    movimentacoes: '<svg viewBox="0 0 48 48"><rect x="4" y="10" width="40" height="28" rx="3" fill="#3aa856"/><rect x="8" y="14" width="32" height="20" rx="2" fill="#5fc47a"/>'
      + '<circle cx="24" cy="24" r="6" fill="#3aa856"/><path d="M24 19v10M21.5 21.5h4a1.8 1.8 0 0 1 0 3.5h-3a1.8 1.8 0 0 0 0 3.5h4" fill="none" stroke="#fff" stroke-width="1.6"/></svg>',
    performance: '<svg viewBox="0 0 48 48"><rect x="4" y="40" width="40" height="3" rx="1" fill="#7a8594"/><rect x="8" y="26" width="7" height="14" rx="1" fill="#9cc0ee"/>'
      + '<rect x="19" y="18" width="7" height="22" rx="1" fill="#5f8fd8"/><rect x="30" y="10" width="7" height="30" rx="1" fill="#3d7bd9"/>'
      + '<path d="M8 20l11-8 9 5 12-11" fill="none" stroke="#3aa856" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/><circle cx="40" cy="6" r="3" fill="#3aa856"/></svg>',
    lotes: '<svg viewBox="0 0 48 48"><rect x="4" y="8" width="32" height="32" rx="3" fill="#fff" stroke="#7a8594" stroke-width="2"/><rect x="4" y="8" width="32" height="8" rx="2" fill="#d9541e"/>'
      + '<path d="M11 5v6M29 5v6" stroke="#5b6470" stroke-width="3" stroke-linecap="round"/><path d="M10 23h6M19 23h6M10 30h6" stroke="#9aa3ad" stroke-width="3"/>'
      + '<circle cx="35" cy="35" r="10" fill="#e9b45a"/><path d="M35 29v6l4 3" fill="none" stroke="#fff" stroke-width="2.5" stroke-linecap="round"/></svg>',
    produtos: '<svg viewBox="0 0 48 48"><path d="M24 4l18 9v22L24 44 6 35V13z" fill="#e9b45a"/><path d="M24 4l18 9-18 9L6 13z" fill="#f6d28c"/>'
      + '<path d="M24 22v22L6 35V13z" fill="#d59a3c"/><path d="M15 8.5l18 9v6l-4-2v-6L11 6.5z" fill="#c9862b" opacity=".7"/></svg>',
    grupos: '<svg viewBox="0 0 48 48"><path d="M4 12h15l4 5h21v23H4z" fill="#e8b83d"/><path d="M4 18h40v22H4z" fill="#f7d26b"/>'
      + '<path d="M4 18h40v3H4z" fill="#fff" opacity=".35"/></svg>',
    sobre: '<svg viewBox="0 0 48 48"><circle cx="24" cy="24" r="20" fill="#3d7bd9"/><circle cx="24" cy="24" r="20" fill="url(#g)" opacity=".5"/>'
      + '<circle cx="24" cy="14" r="3" fill="#fff"/><path d="M20 20h6v14h3v4H19v-4h3V24h-2z" fill="#fff"/></svg>',
    usuario: '<svg viewBox="0 0 48 48"><rect width="48" height="48" rx="6" fill="#fff"/><circle cx="24" cy="18" r="9" fill="#8fb3e8"/>'
      + '<path d="M8 44c2-10 9-15 16-15s14 5 16 15z" fill="#4f7fd0"/></svg>',
    tema: '<svg viewBox="0 0 48 48"><circle cx="24" cy="24" r="19" fill="#eee" stroke="#888" stroke-width="2"/><circle cx="16" cy="18" r="4" fill="#2f6fd0"/>'
      + '<circle cx="27" cy="14" r="4" fill="#8a8f96"/><circle cx="33" cy="25" r="4" fill="#3aa856"/><circle cx="19" cy="31" r="5" fill="#fff" stroke="#888"/></svg>',
    sair: '<svg viewBox="0 0 48 48"><rect x="6" y="6" width="36" height="36" rx="8" fill="#d9541e"/><path d="M24 12v13" stroke="#fff" stroke-width="4" stroke-linecap="round"/>'
      + '<path d="M16 17a12 12 0 1 0 16 0" fill="none" stroke="#fff" stroke-width="4" stroke-linecap="round"/></svg>',
    configuracoes: '<svg viewBox="0 0 48 48"><path d="M20 4h8l1.2 5.6a15 15 0 0 1 4.2 2.4l5.4-1.8 4 6.9-4.3 3.8a15 15 0 0 1 0 4.8l4.3 3.8-4 6.9-5.4-1.8a15 15 0 0 1-4.2 2.4L28 44h-8l-1.2-5.6a15 15 0 0 1-4.2-2.4l-5.4 1.8-4-6.9 4.3-3.8a15 15 0 0 1 0-4.8L5.2 18.5l4-6.9 5.4 1.8a15 15 0 0 1 4.2-2.4z" fill="#7a8594"/>'
      + '<circle cx="24" cy="24" r="8" fill="#eef1f4"/><circle cx="24" cy="24" r="4" fill="#3d7bd9"/></svg>',
    senha: '<svg viewBox="0 0 48 48"><rect x="10" y="22" width="28" height="20" rx="3" fill="#e9b45a"/><path d="M16 22v-6a8 8 0 0 1 16 0v6" fill="none" stroke="#7a8594" stroke-width="4"/><circle cx="24" cy="31" r="3" fill="#7a4a1f"/><rect x="22.5" y="32" width="3" height="6" fill="#7a4a1f"/></svg>',
    empresa: '<svg viewBox="0 0 48 48"><path d="M8 20h32v22H8z" fill="#f3c25a"/><path d="M6 12h36l-2 8H8z" fill="#e0532f"/><rect x="20" y="28" width="8" height="14" fill="#7a4a1f"/></svg>',
  }

  function html(t) { return Iza.fmt.html(t) }

  function abrirPrograma(id) {
    esconderMenu()
    if (id === 'sobre')
      return sobre()
    var programa = Ext.Array.findBy(PROGRAMAS, function (p) { return p.id === id })
    if (programa && programa.indisponivel)
      return Iza.indisponivel(programa.indisponivel)
    if (telas[id])
      return telas[id]()
    Ext.toast('Em breve', null, 'br')
  }

  // ─── ícones da área de trabalho (os atalhos): um clique seleciona, duplo clique (ou Enter) abre ───
  function iconesHtml() {
    return '<div class="dk-icones">' + visiveis().filter(function (p) { return p.atalho }).map(function (p) {
      return '<a href="#" class="dk-icone" data-id="' + p.id + '" title="' + html(p.dica) + '">'
        + '<span class="dk-figura">' + ICONES[p.icone] + '</span><span class="dk-rotulo">' + html(p.titulo) + '</span></a>'
    }).join('') + '</div>'
  }

  function ligarIcones(el) {
    var todos = el.querySelectorAll('.dk-icone')
    todos.forEach(function (a) {
      a.addEventListener('click', function (e) {
        e.preventDefault()
        todos.forEach(function (x) { x.classList.remove('dk-sel') })
        a.classList.add('dk-sel')
      })
      a.addEventListener('dblclick', function (e) { e.preventDefault(); abrirPrograma(a.getAttribute('data-id')) })
      a.addEventListener('keydown', function (e) { if (e.key === 'Enter') abrirPrograma(a.getAttribute('data-id')) })
    })
    // clique no papel de parede: tira a seleção
    el.addEventListener('click', function (e) {
      if (!e.target.closest('.dk-icone'))
        todos.forEach(function (x) { x.classList.remove('dk-sel') })
    })
  }

  // ─── menu Iniciar: o usuário em cima, os programas à esquerda, empresa e tema à direita, Sair embaixo ───
  function menuHtml(s) {
    var item = function (acao, icone, titulo, dica) {
      return '<a href="#" class="dk-mi" data-acao="' + acao + '"><span class="dk-mi-ico">' + ICONES[icone] + '</span>'
        + '<span><b>' + html(titulo) + '</b>' + (dica ? '<small>' + html(dica) + '</small>' : '') + '</span></a>'
    }
    // os programas por grupo: o título do grupo e, embaixo, os dele (uma linha cada, a dica no tooltip)
    var programas = ''
    var grupoAtual = null
    visiveis().forEach(function (p) {
      if (p.grupo !== grupoAtual) {
        grupoAtual = p.grupo
        programas += '<div class="dk-menu-titulo">' + html(p.grupo) + '</div>'
      }
      programas += '<a href="#" class="dk-mi dk-mi-prog" data-acao="abrir:' + p.id + '" title="' + html(p.dica) + '">'
        + '<span class="dk-mi-ico">' + ICONES[p.icone] + '</span><b>' + html(p.titulo) + '</b></a>'
    })
    var outras = (s.empresas || []).filter(function (e) { return !s.empresa || e.id !== s.empresa.id })
    return '<div class="dk-menu-topo"><span class="dk-menu-avatar">' + ICONES.usuario + '</span>'
      + '<span>' + html(s.usuario ? s.usuario.nome : '') + '</span></div>'
      + '<div class="dk-menu-corpo">'
      + '<div class="dk-menu-esq">' + programas + '</div>'
      + '<div class="dk-menu-dir">'
      + '<div class="dk-menu-titulo">Empresa</div>'
      + '<div class="dk-menu-empresa">' + html(Iza.LOJA) + '</div>'
      + outras.map(function (e) { return item('empresa:' + e.id, 'empresa', e.nome, 'Trocar para esta') }).join('')
      + '<div class="dk-menu-titulo">Tema</div>'
      + item('tema:azul', 'tema', 'Azul' + (window.SIMPLES_TEMA === 'azul' ? ' ✓' : ''), 'Ext JS classic')
      + item('tema:cinza', 'tema', 'Cinza' + (window.SIMPLES_TEMA === 'cinza' ? ' ✓' : ''), 'Ext JS gray')
      + item('tema:moderno-azul', 'tema', 'Moderno azul' + (window.SIMPLES_TEMA === 'moderno-azul' ? ' ✓' : ''), 'Ext JS neptune')
      + item('tema:moderno-grafite', 'tema', 'Moderno grafite' + (window.SIMPLES_TEMA === 'moderno-grafite' ? ' ✓' : ''), 'Ext JS neptune')
      + '</div></div>'
      + '<div class="dk-menu-base"><a href="#" class="dk-sair" data-acao="sair"><span class="dk-mi-ico">' + ICONES.sair + '</span>Sair</a></div>'
  }

  function criarMenu(s) {
    menuIniciar = Ext.create('Ext.Component', {
      floating: true,
      shadow: false,
      cls: 'dk-menu',
      width: 430,
      html: menuHtml(s),
      renderTo: Ext.getBody(),
      hidden: true,
      listeners: {
        afterrender: function (c) {
          c.getEl().on('click', function (e) {
            var alvo = e.getTarget('[data-acao]')
            if (!alvo)
              return
            e.preventDefault()
            var acao = alvo.getAttribute('data-acao').split(':')
            if (acao[0] === 'abrir')
              abrirPrograma(acao[1])
            else if (acao[0] === 'tema')
              trocarTema(acao[1])
            else if (acao[0] === 'empresa')
              trocarEmpresa(Number(acao[1]))
            else if (acao[0] === 'sair')
              Ext.Msg.confirm('Sair', 'Encerrar a sessão do Simples PDV?', function (b) { if (b === 'yes') Iza.sessao.sair() })
          })
        },
      },
    })
    // clique fora do menu (e fora do Iniciar) fecha
    Ext.getDoc().on('mousedown', function (e) {
      if (menuIniciar.isVisible() && !e.within(menuIniciar.getEl()) && !e.getTarget('.dk-iniciar'))
        esconderMenu()
    })
  }

  function alternarMenu() {
    if (menuIniciar.isVisible())
      return esconderMenu()
    var barra = tarefas.getEl()
    menuIniciar.show()
    menuIniciar.setXY([barra.getX(), barra.getY() - menuIniciar.getHeight()])
    tarefas.down('#iniciar').addCls('dk-iniciar-aberto')
  }

  function esconderMenu() {
    if (menuIniciar && menuIniciar.isVisible())
      menuIniciar.hide()
    tarefas && tarefas.down('#iniciar').removeCls('dk-iniciar-aberto')
  }

  // o tema é carregado na abertura da página (index.html): grava a escolha e recarrega
  function trocarTema(tema) {
    try { localStorage.setItem('simples-pdv-tema', tema) } catch (e) { /* sem armazenamento */ }
    if (tema !== window.SIMPLES_TEMA)
      window.location.reload()
  }

  // outra empresa do mesmo usuário: grava na sessão e recarrega (as janelas abertas eram da empresa anterior)
  function trocarEmpresa(id) {
    var s = Iza.sessao.atual()
    var empresa = s && Ext.Array.findBy(s.empresas || [], function (e) { return e.id === id })
    if (!empresa)
      return
    Iza.sessao.entrar(s, empresa)
    window.location.reload()
  }

  // ─── barra de tarefas: um botão por janela (clique: traz para frente; se já está na frente, minimiza) ───
  function registrarNaBarra(janela) {
    var botao = tarefas.down('#janelas').add({
      xtype: 'button',
      text:Ext.String.ellipsis(janela.getTitle(), 26),
      cls: 'dk-tarefa',
      // dividem a barra: até 170px cada; com muitas janelas, encolhem
      flex: 1,
      maxWidth: 170,
      minWidth: 48,
      iconCls: janela.iconCls,
      enableToggle: true,
      toggleGroup: 'dk-tarefas',
      allowDepress: false,
      handler: function () {
        if (janela.isVisible() && botao.dkAtiva)
          return janela.minimize()
        if (!janela.isVisible())
          janela.show()
        janela.toFront()
      },
    })
    janela.on('activate', function () { botao.dkAtiva = true; botao.toggle(true, true) })
    janela.on('deactivate', function () { botao.dkAtiva = false; botao.toggle(false, true) })
    janela.on('hide', function () { botao.dkAtiva = false; botao.toggle(false, true) })
    janela.on('destroy', function () { tarefas.down('#janelas').remove(botao) })
    janela.on('titlechange', function (_j, titulo) { botao.setText(Ext.String.ellipsis(titulo, 26)) })
  }

  function relogio() {
    var el = tarefas && tarefas.down('#relogio')
    if (el)
      el.setText(Ext.Date.format(new Date(), 'H:i'))
  }

  function sobre() {
    janela({
      title: 'Sobre o Simples PDV',
      iconCls: 'iza-ico-janela',
      maximized: false,
      width: 420,
      height: 250,
      maximizable: false,
      resizable: false,
      bodyPadding: 18,
      html: '<div class="dk-sobre"><div class="dk-sobre-ico">' + ICONES.sobre + '</div><div>'
        + '<b>Simples PDV</b><br>Área de trabalho com Ext JS 6.2.0 GPL (toolkit classic).<br><br>'
        + 'Software livre sob a GNU GPL v3 (ou posterior). Consome a API do IzaPay.<br><br>'
        + '© 2026 IzaTec</div></div>',
    })
  }

  // a janela de um módulo, presa à área de trabalho, com o botão na barra. Abre maximizada (maximized: false = não);
  // o restaurar volta ao tamanho dela, no centro da área
  function janela(config) {
    var maximizar = config.maximized !== false
    var cfg = Ext.apply({
      xtype: 'window',
      constrain: true,
      maximizable: true,
      minimizable: true,
      closeAction: 'destroy',
      listeners: { minimize: function (j) { j.hide() } },
    }, config)
    // maximiza depois de posicionar (assim o restaurar volta ao centro)
    cfg.maximized = false
    var w = area.add(cfg)
    registrarNaBarra(w)
    w.show()
    var largura = area.body.getWidth()
    var altura = area.body.getHeight()
    // não cabe na área: maximizada (e sem centro para voltar)
    if (w.getWidth() > largura || w.getHeight() > altura)
      return w.maximize()
    var x = Math.round((largura - w.getWidth()) / 2)
    var y = Math.round((altura - w.getHeight()) / 2)
    var ocupado = function () {
      return area.query('window').some(function (o) {
        if (o === w || !o.isVisible() || o.maximized)
          return false
        var p = o.getPosition(true)
        return Math.abs(p[0] - x) < 12 && Math.abs(p[1] - y) < 12
      })
    }
    for (var i = 0; i < 8 && ocupado() && x + w.getWidth() + 24 <= largura && y + w.getHeight() + 24 <= altura; i++) {
      x += 24
      y += 24
    }
    w.setPosition(x, y)
    if (maximizar)
      w.maximize()
    return w
  }

  return {
    registrar: function (id, abrir) {
      telas[id] = abrir
    },
    janela: janela,
    trocarTema: trocarTema,

    // os dados da loja mudaram (Configurações › Empresa): a sessão, a barra de tarefas e o menu Iniciar
    atualizarEmpresa: function (empresa) {
      var s = Iza.sessao.atual()
      if (!s)
        return
      s.empresas = (s.empresas || []).map(function (e) { return e.id === empresa.id ? empresa : e })
      Iza.sessao.entrar(s, empresa)
      var nome = tarefas && tarefas.down('#empresaNome')
      if (nome)
        nome.setText(html(Iza.LOJA))
      if (menuIniciar)
        menuIniciar.setHtml(menuHtml(Iza.sessao.atual()))
    },

    abrir: function () {
      var s = Iza.sessao.atual()
      admin = !!(s.usuario && s.usuario.admin)
      Ext.create('Ext.container.Viewport', {
        layout: 'border',
        cls: 'dk',
        items: [
          {
            region: 'center', xtype: 'panel', itemId: 'area', layout: 'absolute', border: false, bodyCls: 'dk-papel',
            html: iconesHtml(),
          },
          {
            region: 'south', xtype: 'toolbar', itemId: 'tarefas', cls: 'dk-barra', height: 36, padding: 0,
            items: [
              { itemId: 'iniciar', text: 'Iniciar', cls: 'dk-iniciar', handler: function () { alternarMenu() } },
              { xtype: 'container', itemId: 'janelas', flex: 1, layout: { type: 'hbox', align: 'middle' }, cls: 'dk-janelas', defaults: { margin: '0 3 0 0' } },
              {
                xtype: 'container', cls: 'dk-bandeja', layout: { type: 'hbox', align: 'middle' },
                items: [
                  { xtype: 'tbtext', itemId: 'empresaNome', cls: 'dk-bandeja-empresa', text: html(Iza.LOJA) },
                  { xtype: 'tbtext', itemId: 'relogio', cls: 'dk-relogio', text: '' },
                ],
              },
            ],
          },
        ],
        listeners: {
          afterrender: function (v) {
            area = v.down('#area')
            tarefas = v.down('#tarefas')
            ligarIcones(area.body.dom)
            criarMenu(s)
            relogio()
            Ext.TaskManager.start({ run: relogio, interval: 15000 })
            // o autoatendimento estava aberto e a página recarregou: volta direto para ele
            if (Iza.pdv.ligado())
              telas.pdv()
          },
        },
      })
    },
  }
})()
