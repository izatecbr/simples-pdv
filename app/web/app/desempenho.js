// Comercialização › Desempenho (núcleo novo, só o administrador): como a loja anda. Cada aba só consulta a API quando é
// aberta (e no Atualizar):
//   Vendas: os 12 meses do ano (vendas, itens, faturamento, ticket, variação) e o melhor mês
//   Mais vendidos: o ranking do período, com a curva ABC
//   Produto x mês: a matriz do ano, em valor ou quantidade
//   Estoque: a loja, o depósito e quantos dias duram no ritmo de venda, com o que fazer
window.Iza = window.Iza || {}

Iza.desempenho = (function () {
  var aberta = null
  var MESES = ['JAN', 'FEV', 'MAR', 'ABR', 'MAI', 'JUN', 'JUL', 'AGO', 'SET', 'OUT', 'NOV', 'DEZ']
  var sigla = function (u) { var x = Iza.unidade(u); return x ? x.sigla : '' }
  var qtd = function (v, u) { return Iza.fmt.quantidade(v) + ' <span style="color:#888">' + sigla(u) + '</span>' }
  var vazio = '<span style="color:#999">—</span>'
  // a etiqueta colorida da situação
  var etiqueta = function (x) {
    return '<span style="display:inline-block;padding:1px 7px;border-radius:9px;font-weight:bold;color:' + x[0] + ';background:' + x[1] + '">' + x[2] + '</span>'
  }
  var ESTOQUE = {
    REPOR: ['#1d4f85', '#e3eefa', 'Repor na loja'],
    COMPRAR: ['#c0392b', '#fbe5e3', 'Comprar'],
    PARADO: ['#b26a00', '#fff1db', 'Parado'],
    OK: ['#2a7d3b', '#e3f4e6', 'OK'],
    SEM_VENDA: ['#888', '#f1f1f1', 'Sem venda'],
  }
  var CURVA = { A: ['#2a7d3b', '#e3f4e6', 'A'], B: ['#1d4f85', '#e3eefa', 'B'], C: ['#888', '#f1f1f1', 'C'] }

  // os anos para escolher (o atual e os 2 anteriores)
  var anos = function () { var a = new Date().getFullYear(); return [a, a - 1, a - 2].map(function (x) { return { id: x, nome: String(x) } }) }
  var comboAno = function (itemId) {
    return {
      xtype: 'combo', itemId: itemId, fieldLabel: 'Ano', labelWidth: 28, width: 110, editable: false, queryMode: 'local',
      displayField: 'nome', valueField: 'id', value: new Date().getFullYear(), store: { fields: ['id', 'nome'], data: anos() },
      listeners: { change: function (c) { c.up('[carregar]').carregar() } },
    }
  }
  var atualizar = { text: 'Atualizar', iconCls: 'iza-ico-buscar', handler: function (b) { b.up('[carregar]').carregar() } }

  // um painel que carrega na primeira vez que é aberto e no Atualizar; carregar(painel) devolve a promessa da API
  function painel(config, carregar) {
    var p = Ext.create('Ext.panel.Panel', Ext.apply({ layout: 'fit' }, config))
    p.carregar = function () {
      p.setLoading('Carregando...')
      carregar(p).then(function () { p.setLoading(false) }, function () { p.setLoading(false) })
    }
    p.on('activate', function () { if (!p.carregado) { p.carregado = true; p.carregar() } })
    return p
  }

  // abas que carregam só a aberta (inclusive a primeira, ao aparecer)
  function abas(config) {
    return Ext.apply({
      xtype: 'tabpanel', plain: true,
      listeners: {
        afterrender: function (t) { var a = t.getActiveTab(); if (a && a.carregar && !a.carregado) { a.carregado = true; a.carregar() } },
      },
    }, config)
  }

  // ─── Vendas: os 12 meses do ano e o melhor ───
  function vendas() {
    var store = Ext.create('Ext.data.Store', { fields: ['periodo', 'legenda', 'vendas', 'itens', 'faturamento', 'ticket', 'variacao', 'melhor'] })
    var maior = 0
    return painel({
      title: 'Vendas',
      tbar: [comboAno('ano'), atualizar, '->', { xtype: 'tbtext', itemId: 'resumo', text: '' }],
      items: [{
        xtype: 'grid', store: store, columnLines: true,
        columns: [
          { text: 'Mês', dataIndex: 'legenda', width: 100, renderer: function (v, _m, r) { return r.get('melhor') ? '<b>★ ' + v + '</b>' : v } },
          { text: 'Vendas', dataIndex: 'vendas', width: 80, align: 'right' },
          { text: 'Itens', dataIndex: 'itens', width: 90, align: 'right', renderer: Iza.fmt.quantidade },
          { text: 'Faturamento', dataIndex: 'faturamento', width: 120, align: 'right', renderer: function (v) { return '<b>' + Iza.fmt.real(v) + '</b>' } },
          {
            text: '', dataIndex: 'faturamento', flex: 1, minWidth: 160, sortable: false,
            renderer: function (v, _m, r) {
              return '<div style="height:12px;border-radius:3px;background:' + (r.get('melhor') ? '#2a7d3b' : '#3f6f9a') + ';width:' + (maior ? Math.round(100 * v / maior) : 0) + '%"></div>'
            },
          },
          { text: 'Ticket médio', dataIndex: 'ticket', width: 110, align: 'right', renderer: Iza.fmt.real },
          {
            text: 'Variação', dataIndex: 'variacao', width: 95, align: 'right',
            renderer: function (v) {
              if (v === null || v === undefined) return vazio
              return '<span style="color:' + (v >= 0 ? '#2a7d3b' : '#c0392b') + '">' + (v >= 0 ? '▲ +' : '▼ ') + Iza.fmt.quantidade(v) + '%</span>'
            },
          },
        ],
      }],
    }, function (p) {
      return Iza.api.get('/desempenho/vendas', { ano: p.down('#ano').getValue() }).then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar as vendas.')
        var linhas = resposta.body || []
        maior = linhas.reduce(function (m, l) { return Math.max(m, l.faturamento) }, 0)
        store.loadData(linhas)
        var total = linhas.reduce(function (s, l) { return s + l.faturamento }, 0)
        var comVenda = linhas.filter(function (l) { return l.vendas > 0 })
        var melhor = linhas.filter(function (l) { return l.melhor })[0]
        p.down('#resumo').setText(melhor
          ? '★ Melhor mês: <b>' + melhor.legenda + '</b> (' + Iza.fmt.real(melhor.faturamento) + ') · Ano: <b>' + Iza.fmt.real(total) + '</b> · Média: ' + Iza.fmt.real(total / comVenda.length)
          : 'Nenhuma venda no ano.')
      })
    })
  }

  // ─── Mais vendidos: o ranking do período, com a curva ABC ───
  function maisVendidos() {
    var store = Ext.create('Ext.data.Store', { fields: ['posicao', 'produto', 'nome', 'unidade', 'quantidade', 'valor', 'participacao', 'acumulado', 'curva'] })
    var hoje = new Date()
    var meses = []
    for (var a = hoje.getFullYear(); a >= hoje.getFullYear() - 2; a--)
      for (var m = (a === hoje.getFullYear() ? hoje.getMonth() : 11); m >= 0; m--)
        meses.push({ id: (a % 100) * 100 + m + 1, nome: MESES[m] + '/' + a })
    var comboMes = function (itemId, rotulo, valor) {
      return {
        xtype: 'combo', itemId: itemId, fieldLabel: rotulo, labelWidth: itemId === 'de' ? 22 : 26, width: itemId === 'de' ? 130 : 134, editable: false,
        queryMode: 'local', displayField: 'nome', valueField: 'id', value: valor, store: { fields: ['id', 'nome'], data: meses },
      }
    }
    var inicioAno = (hoje.getFullYear() % 100) * 100 + 1
    return painel({
      title: 'Mais vendidos',
      tbar: [
        comboMes('de', 'De', inicioAno), comboMes('ate', 'Até', meses[0].id), atualizar,
        '->', { xtype: 'tbtext', itemId: 'resumo', text: '' },
      ],
      items: [{
        xtype: 'grid', store: store, columnLines: true, emptyText: 'Nenhuma venda no período.',
        columns: [
          { text: '#', dataIndex: 'posicao', width: 45, align: 'right' },
          { text: 'Produto', dataIndex: 'nome', flex: 1, minWidth: 220, renderer: function (v, _m, r) { return (r.get('posicao') === 1 ? '🏆 ' : '') + Iza.fmt.html(v) } },
          { text: 'Quantidade', dataIndex: 'quantidade', width: 100, align: 'right', renderer: function (v, _m, r) { return qtd(v, r.get('unidade')) } },
          { text: 'Faturado', dataIndex: 'valor', width: 110, align: 'right', renderer: function (v) { return '<b>' + Iza.fmt.real(v) + '</b>' } },
          {
            text: 'Participação', dataIndex: 'participacao', width: 150,
            renderer: function (v) {
              return '<div style="display:flex;align-items:center;gap:6px"><div style="flex:1;height:8px;background:#eceff2;border-radius:4px;overflow:hidden">'
                + '<div style="height:100%;width:' + Math.min(v, 100) + '%;background:#3f6f9a"></div></div><span style="width:42px;text-align:right">' + Iza.fmt.quantidade(v) + '%</span></div>'
            },
          },
          { text: 'Acumulado', dataIndex: 'acumulado', width: 85, align: 'right', renderer: function (v) { return Iza.fmt.quantidade(v) + '%' } },
          { text: 'Curva', dataIndex: 'curva', width: 65, align: 'center', tooltip: 'A: até 80% do faturamento · B: até 95% · C: o resto', renderer: function (c) { return etiqueta(CURVA[c] || CURVA.C) } },
        ],
      }],
    }, function (p) {
      return Iza.api.get('/desempenho/ranking', { de: p.down('#de').getValue(), ate: p.down('#ate').getValue() }).then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar o ranking.')
        var linhas = resposta.body || []
        store.loadData(linhas)
        var conta = { A: 0, B: 0, C: 0 }
        linhas.forEach(function (l) { conta[l.curva]++ })
        p.down('#resumo').setText(linhas.length
          ? '🏆 <b>' + Iza.fmt.html(linhas[0].nome) + '</b> · Curva: A ' + conta.A + ' · B ' + conta.B + ' · C ' + conta.C + ' produto(s)'
          : '')
      })
    })
  }

  // ─── Matriz: Produto (linha) x Mês (coluna), em quantidade ou valor; o melhor mês de cada produto em destaque ───
  function matriz() {
    var campos = ['produto', 'nome', 'unidade', 'quantidade', 'valor', 'quantidades', 'valores']
    var store = Ext.create('Ext.data.Store', { fields: campos })
    var medida = 'valor'
    var celula = function (mes) {
      return function (_v, meta, r) {
        var lista = r.get(medida === 'valor' ? 'valores' : 'quantidades') || []
        var v = lista[mes] || 0
        if (!v) return '<span style="color:#ccc">·</span>'
        var maior = Math.max.apply(null, lista)
        // calor: quanto mais perto do melhor mês do produto, mais forte
        meta.style = 'background:rgba(63,111,154,' + (0.08 + 0.42 * v / maior).toFixed(2) + ')'
        // na célula, o valor sem centavos (cabe; o total da linha mostra com centavos)
        var texto = medida === 'valor' ? Ext.util.Format.number(v, '0.000/i') : Iza.fmt.quantidade(v)
        meta.tdAttr = 'data-qtip="' + (medida === 'valor' ? Iza.fmt.real(v) : Iza.fmt.quantidade(v)) + '"'
        return v === maior ? '<b>' + texto + '</b>' : texto
      }
    }
    var colunas = [{ text: 'Produto', dataIndex: 'nome', width: 190, renderer: Iza.fmt.html }]
    // os 12 meses dividem a largura
    MESES.forEach(function (m, i) { colunas.push({ text: m, flex: 1, minWidth: 48, align: 'right', sortable: false, renderer: celula(i) }) })
    colunas.push({
      text: 'Total', width: 105, align: 'right',
      renderer: function (_v, _m, r) { return '<b>' + (medida === 'valor' ? Iza.fmt.real(r.get('valor')) : qtd(r.get('quantidade'), r.get('unidade'))) + '</b>' },
    })
    return painel({
      title: 'Produto x mês',
      tbar: [
        comboAno('ano'),
        {
          xtype: 'segmentedbutton', allowDepress: false,
          items: [{ text: 'Valor (R$)', value: 'valor', pressed: true }, { text: 'Quantidade', value: 'quantidade' }],
          listeners: { change: function (s, v) { medida = v; s.up('[carregar]').down('grid').getView().refresh() } },
        },
        atualizar,
        '->',
        { xtype: 'tbtext', html: '<span class="iza-dica">Em negrito: o melhor mês de cada produto</span>' },
      ],
      items: [{ xtype: 'grid', store: store, columnLines: true, emptyText: 'Nenhuma venda no ano.', columns: colunas }],
    }, function (p) {
      return Iza.api.get('/desempenho/matriz', { ano: p.down('#ano').getValue() }).then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar a matriz.')
        store.loadData(resposta.body || [])
      })
    })
  }

  // ─── Estoque: quantos dias dura e o que fazer ───
  function estoque() {
    var store = Ext.create('Ext.data.Store', { fields: ['produto', 'nome', 'unidade', 'loja', 'deposito', 'porDia', 'duraLoja', 'dura', 'situacao'] })
    var dias = function (v) { return v === null || v === undefined ? vazio : v > 365 ? '+ de 1 ano' : v + ' dia(s)' }
    return painel({
      title: 'Estoque',
      tbar: [
        atualizar,
        { xtype: 'tbtext', html: '<span class="iza-dica">Pelo ritmo de venda dos últimos 30 dias</span>' },
        '->',
        { xtype: 'tbtext', itemId: 'resumo', text: '' },
      ],
      items: [{
        xtype: 'grid', store: store, columnLines: true, emptyText: 'Nenhum produto cadastrado.',
        columns: [
          { text: 'Produto', dataIndex: 'nome', flex: 1, minWidth: 200, renderer: Iza.fmt.html },
          { text: 'Na loja', dataIndex: 'loja', width: 90, align: 'right', renderer: function (v, _m, r) { return '<b style="color:' + (v < 0 ? '#c0392b' : '#222') + '">' + qtd(v, r.get('unidade')) + '</b>' } },
          { text: 'No depósito', dataIndex: 'deposito', width: 95, align: 'right', tooltip: 'Já na unidade em que a loja vende', renderer: function (v, _m, r) { return v ? qtd(v, r.get('unidade')) : vazio } },
          { text: 'Vende por dia', dataIndex: 'porDia', width: 95, align: 'right', renderer: function (v) { return v ? Iza.fmt.quantidade(v) : vazio } },
          { text: 'Dura na loja', dataIndex: 'duraLoja', width: 95, align: 'right', renderer: dias },
          { text: 'Com o depósito', dataIndex: 'dura', width: 105, align: 'right', renderer: dias },
          {
            text: 'Situação', dataIndex: 'situacao', width: 120,
            tooltip: 'Repor: na loja para menos de 3 dias · Comprar: tudo para menos de 7 dias · Parado: tem estoque e não vendeu',
            renderer: function (s) { return etiqueta(ESTOQUE[s] || ESTOQUE.OK) },
          },
        ],
      }],
    }, function (p) {
      return Iza.api.get('/desempenho/estoque').then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar o estoque.')
        var linhas = resposta.body || []
        store.loadData(linhas)
        var conta = {}
        linhas.forEach(function (l) { conta[l.situacao] = (conta[l.situacao] || 0) + 1 })
        p.down('#resumo').setText(Object.keys(ESTOQUE).filter(function (s) { return conta[s] }).map(function (s) {
          return '<span style="color:' + ESTOQUE[s][0] + '">■</span> ' + conta[s] + ' ' + ESTOQUE[s][2].toLowerCase()
        }).join(' &nbsp; '))
      })
    })
  }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    aberta = Iza.desktop.janela({
      title: 'Desempenho',
      iconCls: 'iza-ico-janela',
      width: 1100,
      height: 600,
      layout: 'fit',
      items: [abas({ items: [vendas(), maisVendidos(), matriz(), estoque()] })],
    })
    return aberta
  }

  Iza.desktop.registrar('desempenho', abrir)
  return { abrir: abrir }
})()
