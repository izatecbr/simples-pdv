// Comercialização › Desempenho (núcleo novo, só o administrador): como a loja anda. Cada aba só consulta a API quando é
// aberta (e no Atualizar):
//   Vendas: os 12 meses do ano (vendas, itens, faturamento, ticket, variação) e o melhor mês
//   Horário de pico: as vendas por hora no dia, na semana ou no mês, e o mapa dia da semana x hora
//   Produtos: Mais vendidos (ranking com a curva ABC), Metas do mês, Estoque (quantos dias dura e o que fazer) e Produto x mês
//   Atendentes: o Mês (faturado, projeção e a meta, que dá para mudar na tela para simular) e o Ano (atendente x mês); a
//   venda sem atendente é do autoatendimento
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
  var META = {
    BATIDA: ['#2a7d3b', '#e3f4e6', 'Meta batida'],
    NO_RITMO: ['#1d4f85', '#e3eefa', 'No ritmo'],
    ATENCAO: ['#b26a00', '#fff1db', 'Atenção'],
    ABAIXO: ['#c0392b', '#fbe5e3', 'Abaixo'],
    SEM_META: ['#888', '#f1f1f1', 'Sem meta'],
  }
  var ESTOQUE = {
    REPOR: ['#1d4f85', '#e3eefa', 'Repor na loja'],
    COMPRAR: ['#c0392b', '#fbe5e3', 'Comprar'],
    EXCESSO: ['#7a3fa0', '#f1e6f8', 'Excesso'],
    PARADO: ['#b26a00', '#fff1db', 'Parado'],
    OK: ['#2a7d3b', '#e3f4e6', 'OK'],
    SEM_VENDA: ['#888', '#f1f1f1', 'Sem venda'],
  }
  var CURVA = { A: ['#2a7d3b', '#e3f4e6', 'A'], B: ['#1d4f85', '#e3eefa', 'B'], C: ['#888', '#f1f1f1', 'C'] }

  // a barrinha com o %
  var participacao = function (v) {
    return '<div style="display:flex;align-items:center;gap:6px"><div style="flex:1;height:8px;background:#eceff2;border-radius:4px;overflow:hidden">'
      + '<div style="height:100%;width:' + Math.min(v, 100) + '%;background:#3f6f9a"></div></div><span style="width:42px;text-align:right">' + Iza.fmt.quantidade(v) + '%</span></div>'
  }
  // o fundo da célula: quanto mais perto do maior (1), mais forte
  var calor = function (parte) { return 'background:rgba(63,111,154,' + (0.08 + 0.42 * parte).toFixed(2) + ')' }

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
            text: 'Participação', dataIndex: 'participacao', width: 150, renderer: participacao,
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
        meta.style = calor(v / maior)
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

  // ─── Metas do mês ───
  function metas() {
    var store = Ext.create('Ext.data.Store', { fields: ['produto', 'nome', 'unidade', 'metaDia', 'meta', 'vendido', 'valor', 'projecao', 'percentual', 'situacao'] })
    var hoje = new Date()
    var meses = []
    for (var i = 0; i < 12; i++) {
      var d = Ext.Date.add(new Date(hoje.getFullYear(), hoje.getMonth(), 1), Ext.Date.MONTH, -i)
      meses.push({ id: (d.getFullYear() % 100) * 100 + d.getMonth() + 1, nome: MESES[d.getMonth()] + '/' + d.getFullYear() + (i === 0 ? ' (atual)' : '') })
    }
    return painel({
      title: 'Metas do mês',
      tbar: [
        {
          xtype: 'combo', itemId: 'mes', fieldLabel: 'Mês', labelWidth: 30, width: 190, editable: false, queryMode: 'local',
          displayField: 'nome', valueField: 'id', value: meses[0].id, store: { fields: ['id', 'nome'], data: meses },
          listeners: { change: function (c) { c.up('[carregar]').carregar() } },
        },
        atualizar,
        '->',
        { xtype: 'tbtext', itemId: 'resumo', text: '' },
      ],
      items: [{
        xtype: 'grid', store: store, columnLines: true, emptyText: 'Nenhum produto de venda ativo.',
        columns: [
          { text: 'Produto', dataIndex: 'nome', flex: 1, minWidth: 220, renderer: Iza.fmt.html },
          { text: 'Meta/dia', dataIndex: 'metaDia', width: 85, align: 'right', renderer: function (v, _m, r) { return v ? qtd(v, r.get('unidade')) : vazio } },
          { text: 'Meta no mês', dataIndex: 'meta', width: 95, align: 'right', tooltip: 'A meta por dia x os dias do mês', renderer: function (v, _m, r) { return v ? qtd(v, r.get('unidade')) : vazio } },
          { text: 'Vendido', dataIndex: 'vendido', width: 90, align: 'right', renderer: function (v, _m, r) { return '<b>' + qtd(v, r.get('unidade')) + '</b>' } },
          {
            text: '% da meta', dataIndex: 'percentual', width: 150,
            renderer: function (v, _m, r) {
              if (!r.get('meta')) return ''
              var cor = (META[r.get('situacao')] || META.SEM_META)[0]
              return '<div style="display:flex;align-items:center;gap:6px"><div style="flex:1;height:8px;background:#eceff2;border-radius:4px;overflow:hidden">'
                + '<div style="height:100%;width:' + Math.min(v, 100) + '%;background:' + cor + '"></div></div><span style="width:44px;text-align:right">' + Iza.fmt.quantidade(v) + '%</span></div>'
            },
          },
          { text: 'Projeção', dataIndex: 'projecao', width: 95, align: 'right', tooltip: 'No ritmo atual, quanto vai vender até o fim do mês', renderer: function (v, _m, r) { return qtd(v, r.get('unidade')) } },
          { text: 'Faturado', dataIndex: 'valor', width: 100, align: 'right', renderer: Iza.fmt.real },
          { text: 'Situação', dataIndex: 'situacao', width: 110, renderer: function (s) { return etiqueta(META[s] || META.SEM_META) } },
        ],
      }],
    }, function (p) {
      return Iza.api.get('/desempenho/metas', { periodo: p.down('#mes').getValue() }).then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar as metas.')
        var linhas = resposta.body || []
        // com meta primeiro, do mais longe da meta para o mais perto
        var ordem = { ABAIXO: 0, ATENCAO: 1, NO_RITMO: 2, BATIDA: 3, SEM_META: 4 }
        linhas.sort(function (a, b) { return (ordem[a.situacao] - ordem[b.situacao]) || (a.percentual - b.percentual) })
        store.loadData(linhas)
        var conta = {}
        linhas.forEach(function (l) { conta[l.situacao] = (conta[l.situacao] || 0) + 1 })
        p.down('#resumo').setText(['BATIDA', 'NO_RITMO', 'ATENCAO', 'ABAIXO', 'SEM_META'].filter(function (s) { return conta[s] }).map(function (s) {
          return '<span style="color:' + META[s][0] + '">■</span> ' + conta[s] + ' ' + META[s][2].toLowerCase()
        }).join(' &nbsp; '))
      })
    })
  }

  // a situação do atendente pela meta (R$ no mês): as mesmas regras das metas de produto
  var situacaoMeta = function (meta, faturado, projecao) {
    return meta <= 0 ? 'SEM_META' : faturado >= meta ? 'BATIDA' : projecao >= meta ? 'NO_RITMO' : projecao >= meta * 0.7 ? 'ATENCAO' : 'ABAIXO'
  }

  // ─── Mês: cada atendente com o faturado, a projeção e a meta. A meta vem do cadastro e pode ser mudada aqui (igual
  // para todos ou na linha de cada um) só para simular: não grava ───
  function atendentesMes() {
    var store = Ext.create('Ext.data.Store', { fields: ['usuario', 'nome', 'meta', 'vendas', 'faturamento', 'ticket', 'projecao', 'percentual', 'situacao'] })
    var hoje = new Date()
    var meses = []
    for (var i = 0; i < 12; i++) {
      var d = Ext.Date.add(new Date(hoje.getFullYear(), hoje.getMonth(), 1), Ext.Date.MONTH, -i)
      meses.push({ id: (d.getFullYear() % 100) * 100 + d.getMonth() + 1, nome: MESES[d.getMonth()] + '/' + d.getFullYear() + (i === 0 ? ' (atual)' : '') })
    }
    // % e situação de uma linha (depois de carregar ou de mudar a meta)
    var calcular = function (r) {
      var meta = r.get('meta') || 0
      r.set({ percentual: meta > 0 ? Math.round(1000 * r.get('faturamento') / meta) / 10 : 0, situacao: situacaoMeta(meta, r.get('faturamento'), r.get('projecao')) }, { commit: true })
    }
    var resumir = function (p) {
      var fat = 0, meta = 0, proj = 0, equipe = 0
      store.each(function (r) { fat += r.get('faturamento'); meta += r.get('meta') || 0; proj += r.get('projecao'); if (r.get('usuario')) equipe += r.get('faturamento') })
      p.down('#resumo').setText('Faturado: <b>' + Iza.fmt.real(fat) + '</b> · Projeção: ' + Iza.fmt.real(proj)
        + (meta > 0 ? ' · Meta da equipe: ' + Iza.fmt.real(meta) + ' (<b>' + Iza.fmt.quantidade(Math.round(1000 * equipe / meta) / 10) + '%</b>)' : ''))
    }
    return painel({
      title: 'Mês',
      tbar: [
        {
          xtype: 'combo', itemId: 'mes', fieldLabel: 'Mês', labelWidth: 30, width: 190, editable: false, queryMode: 'local',
          displayField: 'nome', valueField: 'id', value: meses[0].id, store: { fields: ['id', 'nome'], data: meses },
          listeners: { change: function (c) { c.up('[carregar]').carregar() } },
        },
        atualizar,
        '-',
        { xtype: 'izamoeda', itemId: 'todos', fieldLabel: 'Meta para todos', labelWidth: 100, width: 220, value: 0 },
        {
          text: 'Aplicar', tooltip: 'Usa este valor como a meta de todos (só nesta tela: não grava)',
          handler: function (b) {
            var p = b.up('[carregar]')
            var valor = p.down('#todos').getValue() || 0
            store.each(function (r) { if (r.get('usuario')) r.set('meta', valor, { commit: true }); calcular(r) })
            resumir(p)
          },
        },
        '->',
        { xtype: 'tbtext', itemId: 'resumo', text: '' },
      ],
      items: [{
        xtype: 'grid', store: store, columnLines: true, emptyText: 'Nenhuma venda no mês (nem atendente com meta).',
        plugins: {
          ptype: 'cellediting', clicksToEdit: 1,
          listeners: {
            // o autoatendimento não tem meta
            beforeedit: function (_e, ctx) { return !!ctx.record.get('usuario') },
            edit: function (_e, ctx) { ctx.record.commit(); calcular(ctx.record); resumir(ctx.grid.up('[carregar]')) },
          },
        },
        columns: [
          { text: 'Atendente', dataIndex: 'nome', flex: 1, minWidth: 200, renderer: function (v, _m, r) { return (r.get('situacao') === 'BATIDA' ? '🏆 ' : '') + Iza.fmt.html(v || ('#' + r.get('usuario'))) } },
          { text: 'Vendas', dataIndex: 'vendas', width: 75, align: 'right' },
          { text: 'Ticket médio', dataIndex: 'ticket', width: 100, align: 'right', renderer: Iza.fmt.real },
          { text: 'Faturado', dataIndex: 'faturamento', width: 110, align: 'right', renderer: function (v) { return '<b>' + Iza.fmt.real(v) + '</b>' } },
          {
            text: 'Meta (R$) ✎', dataIndex: 'meta', width: 110, align: 'right', tooltip: 'A do cadastro (Empresa › Usuários). Clique para mudar só aqui',
            editor: { xtype: 'numberfield', minValue: 0, decimalPrecision: 2, hideTrigger: true },
            renderer: function (v) { return v ? Iza.fmt.real(v) : vazio },
          },
          {
            text: '% da meta', dataIndex: 'percentual', width: 150,
            renderer: function (v, _m, r) {
              if (!r.get('meta')) return ''
              var cor = (META[r.get('situacao')] || META.SEM_META)[0]
              return '<div style="display:flex;align-items:center;gap:6px"><div style="flex:1;height:8px;background:#eceff2;border-radius:4px;overflow:hidden">'
                + '<div style="height:100%;width:' + Math.min(v, 100) + '%;background:' + cor + '"></div></div><span style="width:44px;text-align:right">' + Iza.fmt.quantidade(v) + '%</span></div>'
            },
          },
          { text: 'Projeção', dataIndex: 'projecao', width: 110, align: 'right', tooltip: 'No ritmo atual, quanto vai faturar até o fim do mês', renderer: Iza.fmt.real },
          { text: 'Situação', dataIndex: 'situacao', width: 110, renderer: function (s) { return etiqueta(META[s] || META.SEM_META) } },
        ],
      }],
    }, function (p) {
      return Iza.api.get('/desempenho/atendentes/mes', { periodo: p.down('#mes').getValue() }).then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar os atendentes.')
        store.loadData(resposta.body || [])
        store.each(calcular)
        resumir(p)
      })
    })
  }

  // ─── Atendente (linha) x Mês (coluna), em faturamento ou vendas; o melhor mês de cada um em destaque ───
  function atendentesAno() {
    var store = Ext.create('Ext.data.Store', { fields: ['usuario', 'nome', 'vendas', 'valores', 'total', 'valor'] })
    var medida = 'valor'
    var celula = function (mes) {
      return function (_v, meta, r) {
        var lista = r.get(medida === 'valor' ? 'valores' : 'vendas') || []
        var v = lista[mes] || 0
        if (!v) return '<span style="color:#ccc">·</span>'
        var maior = Math.max.apply(null, lista)
        meta.style = calor(v / maior)
        meta.tdAttr = 'data-qtip="' + (medida === 'valor' ? Iza.fmt.real(v) : v + ' venda(s)') + '"'
        var texto = medida === 'valor' ? Ext.util.Format.number(v, '0.000/i') : String(v)
        return v === maior ? '<b>' + texto + '</b>' : texto
      }
    }
    var colunas = [{ text: 'Atendente', dataIndex: 'nome', width: 170, renderer: Iza.fmt.html }]
    MESES.forEach(function (m, i) { colunas.push({ text: m, flex: 1, minWidth: 50, align: 'right', sortable: false, renderer: celula(i) }) })
    colunas.push({
      text: 'Total', width: 105, align: 'right',
      renderer: function (_v, _m, r) { return '<b>' + (medida === 'valor' ? Iza.fmt.real(r.get('valor')) : r.get('total')) + '</b>' },
    })
    return painel({
      title: 'Ano',
      tbar: [
        comboAno('ano'),
        {
          xtype: 'segmentedbutton', allowDepress: false,
          items: [{ text: 'Valor (R$)', value: 'valor', pressed: true }, { text: 'Vendas', value: 'vendas' }],
          listeners: { change: function (s, v) { medida = v; s.up('[carregar]').down('grid').getView().refresh() } },
        },
        atualizar, '->', { xtype: 'tbtext', html: '<span class="iza-dica">Em negrito: o melhor mês de cada atendente</span>' },
      ],
      items: [{ xtype: 'grid', store: store, columnLines: true, emptyText: 'Nenhuma venda no ano.', columns: colunas }],
    }, function (p) {
      return Iza.api.get('/desempenho/atendentes/ano', { ano: p.down('#ano').getValue() }).then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar os atendentes.')
        store.loadData(resposta.body || [])
      })
    })
  }

  function atendentes() {
    return { title: 'Atendentes', layout: 'fit', items: [abas({ items: [atendentesMes(), atendentesAno()] })] }
  }

  // ─── Horário de pico: as barras por hora e, na semana e no mês, o mapa dia da semana x hora ───
  function horarios() {
    var SEMANA = ['Segunda', 'Terça', 'Quarta', 'Quinta', 'Sexta', 'Sábado', 'Domingo']
    var tipo = 'DIA', medida = 'vendas', dados = null
    var hh = function (h) { return h + 'h' }
    var valor = function (v) { return medida === 'vendas' ? Iza.fmt.quantidade(v) + ' venda(s)' : 'R$ ' + Iza.fmt.real(v) }
    // o número dentro do gráfico: curto (o valor sem centavos)
    var curto = function (v) { return medida === 'vendas' ? Iza.fmt.quantidade(Math.round(v * 10) / 10) : Ext.util.Format.number(v, '0.000/i') }
    var lista = function (x) { return medida === 'vendas' ? x.vendas : x.valores }

    function desenhar(p) {
      var porHora = lista(dados)
      var total = porHora.reduce(function (s, v) { return s + v }, 0)
      var alvo = p.down('#grafico'), resumo = p.down('#resumo')
      var data = function (d) { return d.split('-').reverse().join('/') }
      var intervalo = dados.de === dados.ate ? SEMANA[(new Date(dados.de + 'T12:00').getDay() + 6) % 7] + ', ' + data(dados.de) : data(dados.de) + ' a ' + data(dados.ate)
      if (!total) {
        resumo.setText('')
        return alvo.update('<div class="iza-pico"><h3>' + intervalo + '</h3><p>Nenhuma venda no período.</p></div>')
      }
      // só as horas em que a loja vendeu (da primeira à última)
      var horas = [], primeira = 0, ultima = 23
      while (!porHora[primeira]) primeira++
      while (!porHora[ultima]) ultima--
      for (var h = primeira; h <= ultima; h++) horas.push(h)
      var maior = Math.max.apply(null, porHora), pico = porHora.indexOf(maior)
      resumo.setText('Pico: <b>' + hh(pico) + ' às ' + hh(pico + 1) + '</b> · ' + valor(maior) + ' (' + Math.round(100 * maior / total) + '%) · Total: ' + valor(total))
      var html = '<div class="iza-pico"><h3>' + (medida === 'vendas' ? 'Vendas' : 'Faturamento (R$)') + ' por hora · ' + intervalo + '</h3><div class="iza-pico-barras">'
        + horas.map(function (x) {
          return '<div class="iza-pico-hora" data-qtip="' + hh(x) + ' às ' + hh(x + 1) + ': ' + valor(porHora[x]) + '"><span>' + (porHora[x] ? curto(porHora[x]) : '') + '</span>'
            + '<i' + (x === pico ? ' class="iza-pico-maior"' : '') + ' style="height:' + (100 * porHora[x] / maior * 0.8).toFixed(1) + '%"></i><b>' + hh(x) + '</b></div>'
        }).join('') + '</div>'
      if (tipo !== 'DIA') {
        // na média por dia: o mês pode ter 5 sextas e 4 segundas
        var media = function (d, x) { return d.dias ? lista(d)[x] / d.dias : 0 }
        var topo = 0
        dados.semana.forEach(function (d) { horas.forEach(function (x) { topo = Math.max(topo, media(d, x)) }) })
        html += '<h3>Dia da semana x hora' + (tipo === 'MES' ? ' (média por dia)' : '') + '</h3><table><tr><th></th>' + horas.map(function (x) { return '<th>' + hh(x) + '</th>' }).join('') + '</tr>'
          + dados.semana.map(function (d, i) {
            return '<tr><th>' + SEMANA[i] + '</th>' + horas.map(function (x) {
              var v = media(d, x)
              if (!v) return '<td class="iza-pico-zero">·</td>'
              return '<td style="' + calor(v / topo) + '" data-qtip="' + SEMANA[i] + ', ' + hh(x) + ' às ' + hh(x + 1) + ': ' + valor(Math.round(v * 100) / 100) + '">' + (v === topo ? '<b>' + curto(v) + '</b>' : curto(v)) + '</td>'
            }).join('') + '</tr>'
          }).join('') + '</table>'
      }
      alvo.update(html + '</div>')
    }

    var andar = function (passo) {
      return function (b) {
        var campo = b.up('[carregar]').down('#dia'), d = campo.getValue()
        if (!d) return
        campo.setValue(tipo === 'MES' ? new Date(d.getFullYear(), d.getMonth() + passo, 1) : Ext.Date.add(d, Ext.Date.DAY, passo * (tipo === 'SEMANA' ? 7 : 1)))
      }
    }
    return painel({
      title: 'Horário de pico',
      tbar: [
        {
          xtype: 'segmentedbutton', allowDepress: false,
          items: [{ text: 'Dia', value: 'DIA', pressed: true }, { text: 'Semana', value: 'SEMANA' }, { text: 'Mês', value: 'MES' }],
          listeners: { change: function (s, v) { tipo = v; s.up('[carregar]').carregar() } },
        },
        { text: '◀', tooltip: 'Anterior', handler: andar(-1) },
        {
          xtype: 'izadata', itemId: 'dia', width: 110, value: new Date(), allowBlank: false,
          listeners: { change: function (c) { if (c.isValid() && c.getValue()) c.up('[carregar]').carregar() } },
        },
        { text: '▶', tooltip: 'Próximo', handler: andar(1) },
        {
          xtype: 'segmentedbutton', allowDepress: false,
          items: [{ text: 'Vendas', value: 'vendas', pressed: true }, { text: 'Valor (R$)', value: 'valor' }],
          listeners: { change: function (s, v) { medida = v; if (dados) desenhar(s.up('[carregar]')) } },
        },
        '->', { xtype: 'tbtext', itemId: 'resumo', text: '' },
      ],
      items: [{ xtype: 'component', itemId: 'grafico', scrollable: true }],
    }, function (p) {
      var pedido = { tipo: tipo, dia: Ext.Date.format(p.down('#dia').getValue(), 'Y-m-d') }
      p.pedido = pedido
      return Iza.api.get('/desempenho/horarios', pedido).then(function (resposta) {
        // trocou o dia antes de a resposta chegar: vale a última
        if (p.pedido !== pedido || p.destroyed) return
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar os horários.')
        dados = resposta.body
        desenhar(p)
      })
    })
  }

  // ─── Estoque: quantos dias dura e o que fazer ───
  function estoque() {
    var store = Ext.create('Ext.data.Store', { fields: ['produto', 'nome', 'unidade', 'loja', 'deposito', 'minimo', 'maximo', 'porDia', 'duraLoja', 'dura', 'situacao', 'quantidade'] })
    var dias = function (v) { return v === null || v === undefined ? vazio : v > 365 ? '+ de 1 ano' : v + ' dia(s)' }
    return painel({
      title: 'Estoque',
      tbar: [
        atualizar,
        { xtype: 'tbtext', html: '<span class="iza-dica">Pelo mínimo e máximo do produto e pelo ritmo de venda dos últimos 30 dias</span>' },
        '->',
        { xtype: 'tbtext', itemId: 'resumo', text: '' },
      ],
      items: [{
        xtype: 'grid', store: store, columnLines: true, emptyText: 'Nenhum produto cadastrado.',
        columns: [
          { text: 'Produto', dataIndex: 'nome', flex: 1, minWidth: 200, renderer: Iza.fmt.html },
          { text: 'Na loja', dataIndex: 'loja', width: 80, align: 'right', renderer: function (v, _m, r) { return '<b style="color:' + (v < 0 ? '#c0392b' : '#222') + '">' + qtd(v, r.get('unidade')) + '</b>' } },
          { text: 'No depósito', dataIndex: 'deposito', width: 85, align: 'right', tooltip: 'Já na unidade em que a loja vende', renderer: function (v, _m, r) { return v ? qtd(v, r.get('unidade')) : vazio } },
          { text: 'Mínimo', dataIndex: 'minimo', width: 62, align: 'right', tooltip: 'Na loja, para não faltar (Produtos › Estoque)', renderer: function (v) { return v ? Iza.fmt.quantidade(v) : vazio } },
          { text: 'Máximo', dataIndex: 'maximo', width: 62, align: 'right', tooltip: 'Loja e depósito, para não estragar (Produtos › Estoque)', renderer: function (v) { return v ? Iza.fmt.quantidade(v) : vazio } },
          { text: 'Por dia', dataIndex: 'porDia', width: 60, align: 'right', tooltip: 'A média vendida', renderer: function (v) { return v ? Iza.fmt.quantidade(v) : vazio } },
          { text: 'Dura na loja', dataIndex: 'duraLoja', width: 85, align: 'right', renderer: dias },
          { text: 'Com o depósito', dataIndex: 'dura', width: 100, align: 'right', renderer: dias },
          {
            text: 'Situação', dataIndex: 'situacao', width: 105,
            tooltip: 'Repor: abaixo do mínimo (sem mínimo: para menos de 3 dias) e tem no depósito · Comprar: tudo abaixo do mínimo ou para menos de 7 dias · Excesso: acima do máximo · Parado: tem estoque e não vendeu',
            renderer: function (s) { return etiqueta(ESTOQUE[s] || ESTOQUE.OK) },
          },
          {
            text: 'O que fazer', dataIndex: 'quantidade', width: 125,
            renderer: function (v, _m, r) { return v ? '<b>→ ' + (r.get('situacao') === 'REPOR' ? 'Repor ' : 'Comprar ') + qtd(v, r.get('unidade')) + '</b>' : '' },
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

  function produtos() {
    return { title: 'Produtos', layout: 'fit', items: [abas({ items: [maisVendidos(), metas(), estoque(), matriz()] })] }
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
      items: [abas({ items: [vendas(), horarios(), produtos(), atendentes()] })],
    })
    return aberta
  }

  Iza.desktop.registrar('desempenho', abrir)
  return { abrir: abrir }
})()
