// Comercialização › Produtos (núcleo novo): o que a loja vende. O SKU (código de barras da unidade) é único. A lista
// mostra o que já está à venda e o que falta. Só vende o Habilitado: o que nasce da nota espera a revisão, uma vez só. Repor estoque traz do depósito: das compras das
// mercadorias vinculadas para o saldo do produto.
// A ficha (abas Dados, Estoque e Fiscal; no vínculo, sem o Estoque) é a mesma do vínculo da mercadoria: Iza.produtos.ficha() / preencher() / ler() / travar()
window.Iza = window.Iza || {}

Iza.produtos = (function () {
  var aberta = null
  var ORIGENS = [
    ['0', '0 - Nacional'], ['1', '1 - Estrangeira: importação direta'], ['2', '2 - Estrangeira: mercado interno'],
    ['3', '3 - Nacional, importação 40% a 70%'], ['4', '4 - Nacional, processo produtivo básico'], ['5', '5 - Nacional, importação até 40%'],
    ['6', '6 - Estrangeira direta, sem similar'], ['7', '7 - Estrangeira interna, sem similar'], ['8', '8 - Nacional, importação acima de 70%']]
  var CSOSN = [['102', '102 - Tributada pelo Simples sem crédito'], ['103', '103 - Isenção por faixa de receita'], ['300', '300 - Imune'],
    ['400', '400 - Não tributada pelo Simples'], ['500', '500 - ICMS cobrado antes por ST']]
  var CFOP = [['5102', '5102 - Venda de mercadoria de terceiros'], ['5405', '5405 - Venda com ICMS retido por ST']]
  var PIS_COFINS = [['99', '99 - Outras operações (padrão do Simples)'], ['01', '01 - Tributável alíquota básica'], ['04', '04 - Monofásica: revenda a alíquota zero'],
    ['06', '06 - Alíquota zero'], ['07', '07 - Isenta'], ['08', '08 - Sem incidência'], ['09', '09 - Com suspensão']]
  var CCLASSTRIB = [['000001', '000001 - Tributação integral'], ['200003', '200003 - Redução de 100%'], ['200034', '200034 - Redução de 60%']]
  var CAMPOS = ['pNome', 'pSku', 'pUnidade', 'pPreco', 'pNcm', 'pCest', 'pOrigem', 'pCsosn', 'pCfop', 'pPis', 'pCofins', 'pClass']

  // o preço de venda é só do administrador (a API também confere)
  var admin = function () { return Iza.sessao.atual().usuario.admin }

  // só os da lista (forceSelection): um valor de fora entra na lista ao preencher, para não se perder
  function combo(itemId, rotulo, dados, extra) {
    return Ext.apply({
      xtype: 'combo', itemId: itemId, fieldLabel: rotulo, queryMode: 'local', displayField: 'nome', valueField: 'id', editable: false,
      store: { fields: ['id', 'nome'], data: dados.map(function (x) { return { id: x[0], nome: x[1] } }) },
    }, extra)
  }

  // compra = true (o vínculo da mercadoria): no lugar do preço de venda, o de compra e o saldo dela, só leitura
  function ficha(compra) {
    return {
      xtype: 'tabpanel', itemId: 'ficha', plain: true, height: compra ? 205 : 285, deferredRender: false,
      defaults: { bodyPadding: 8, layout: 'anchor', scrollable: 'y', defaults: { anchor: '100%', labelWidth: 140 } },
      items: [
        {
          title: 'Dados',
          items: [
            { xtype: 'textfield', itemId: 'pNome', fieldLabel: 'Descrição *', maxLength: 120, enforceMaxLength: true, emptyText: 'como sai na tela e no cupom' },
            { xtype: 'textfield', itemId: 'pSku', fieldLabel: 'SKU', maxLength: 60, enforceMaxLength: true, emptyText: 'o código de barras que o caixa bipa' },
            combo('pUnidade', 'Unidade de medida *', Iza.UNIDADES.filter(function (u) { return u.cadastro && u.id !== 'DIA' && u.id !== 'HORA' }).map(function (u) { return [u.id, u.sigla + ' - ' + u.legenda] }), { anchor: '60%' }),
            { xtype: 'izamoeda', itemId: 'pPreco', fieldLabel: 'Preço de venda', anchor: '60%', hidden: !!compra, readOnly: !admin() },
            { xtype: 'component', cls: 'iza-dica', margin: '0 0 0 145', html: 'Só o administrador altera o preço', hidden: !!compra || admin() },
            { xtype: 'checkbox', itemId: 'pHabilitado', fieldLabel: 'Habilitado', boxLabel: 'pode ser vendido', hidden: !!compra },
            { xtype: 'textfield', itemId: 'pCompra', fieldLabel: 'Preço de compra', anchor: '60%', readOnly: true, fieldStyle: 'text-align:right', hidden: !compra },
            { xtype: 'textfield', itemId: 'pSaldo', fieldLabel: 'Saldo', anchor: '60%', readOnly: true, fieldStyle: 'text-align:right', hidden: !compra },
          ],
        },
        {
          title: 'Estoque', itemId: 'pEstoque',
          items: [
            { xtype: 'textfield', itemId: 'pAtual', fieldLabel: 'Na loja', anchor: '60%', readOnly: true, fieldStyle: 'text-align:right' },
            { xtype: 'izaquantidade', itemId: 'pMinimo', fieldLabel: 'Mínimo na loja', casas: 3, anchor: '60%' },
            { xtype: 'component', cls: 'iza-dica', margin: '0 0 6 145', html: 'para não faltar: abaixo dele, o Desempenho avisa para repor ou comprar' },
            { xtype: 'izaquantidade', itemId: 'pMaximo', fieldLabel: 'Máximo', casas: 3, anchor: '60%' },
            { xtype: 'component', cls: 'iza-dica', margin: '0 0 6 145', html: 'para não estragar: soma a loja e o depósito' },
            { xtype: 'izaquantidade', itemId: 'pMeta', fieldLabel: 'Meta por dia', casas: 3, anchor: '60%', readOnly: !admin() },
            { xtype: 'component', cls: 'iza-dica', margin: '0 0 0 145', html: 'quanto se quer vender' + (admin() ? '' : ' (só o administrador altera)') + '. Zero = sem' },
          ],
        },
        {
          title: 'Fiscal',
          items: [
            { xtype: 'checkbox', itemId: 'pFiscalHabilitado', fieldLabel: 'Habilitado', boxLabel: 'pode ir na nota (NFC-e)', hidden: !!compra },
            { xtype: 'component', cls: 'iza-dica', margin: '0 0 6 0', html: '<b>Do produto</b> (vem da nota do fornecedor)' },
            { xtype: 'textfield', itemId: 'pNcm', fieldLabel: 'NCM', emptyText: '8 dígitos', maxLength: 10, anchor: '60%' },
            { xtype: 'textfield', itemId: 'pCest', fieldLabel: 'CEST', emptyText: '7 dígitos', maxLength: 9, anchor: '60%' },
            combo('pOrigem', 'Origem', ORIGENS),
            { xtype: 'component', cls: 'iza-dica', margin: '8 0 6 0', html: '<b>Da venda da loja</b> (sugestão: confira com o contador)' },
            combo('pCsosn', 'CSOSN', CSOSN, {
              // o CFOP acompanha o CSOSN (500 = venda com ST, 5405; os demais, 5102)
              listeners: { select: function (c) { c.up('#ficha').down('#pCfop').setValue(c.getValue() === '500' ? '5405' : '5102') } },
            }),
            combo('pCfop', 'CFOP', CFOP),
            combo('pPis', 'PIS (CST)', PIS_COFINS),
            combo('pCofins', 'COFINS (CST)', PIS_COFINS),
            combo('pClass', 'IBS/CBS (cClassTrib)', CCLASSTRIB),
          ],
        },
      ].filter(function (aba) { return !compra || aba.itemId !== 'pEstoque' }),
    }
  }

  // sem p: o novo, digitado agora, já vem marcado (sem ser admin não há preço, então não dá para habilitar)
  function preencher(janela, p) {
    p = p || { habilitado: admin(), fiscalHabilitado: true }
    var f = p.fiscal || {}
    var e = p.estoque || {}
    var valores = {
      pNome: p.nome || '', pSku: p.sku || '', pUnidade: p.unidade || 'UN', pPreco: p.preco || 0,
      pAtual: Iza.fmt.quantidade(e.atual || 0) + ' ' + (p.unidade || 'UN'), pMinimo: e.minimo || 0, pMaximo: e.maximo || 0, pMeta: e.meta || 0,
      pHabilitado: !!p.habilitado, pFiscalHabilitado: !!p.fiscalHabilitado,
      pNcm: f.ncm || '', pCest: f.cest || '', pOrigem: f.origem || '0', pCsosn: f.csosn || '102', pCfop: f.cfop || '5102',
      pPis: f.pisCst || '99', pCofins: f.cofinsCst || '99', pClass: f.cclasstrib || '000001',
    }
    Ext.Object.each(valores, function (id, v) {
      var c = janela.down('#' + id)
      // o vínculo não tem a aba Estoque
      if (!c) return
      if (c.isXType('combo') && c.getStore().find('id', v, 0, false, true, true) < 0)
        c.getStore().add({ id: v, nome: v })
      c.setValue(v)
    })
  }

  function ler(janela) {
    var v = function (id) { return janela.down('#' + id).getValue() }
    return {
      nome: (v('pNome') || '').trim(), sku: (v('pSku') || '').trim() || null, unidade: v('pUnidade'), preco: v('pPreco') || 0,
      estoque: { minimo: v('pMinimo') || 0, maximo: v('pMaximo') || 0, meta: v('pMeta') || 0 },
      habilitado: v('pHabilitado'), fiscalHabilitado: v('pFiscalHabilitado'),
      fiscal: {
        ncm: v('pNcm'), cest: v('pCest'), origem: v('pOrigem'), csosn: v('pCsosn'), cfop: v('pCfop'),
        pisCst: v('pPis'), cofinsCst: v('pCofins'), cclasstrib: v('pClass'),
      },
    }
  }

  function travar(janela, sim) {
    CAMPOS.forEach(function (id) { janela.down('#' + id).setReadOnly(sim) })
  }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'nome', 'sku', 'unidade', 'preco', 'estoque', 'fiscal', 'fiscalHabilitado', 'habilitado', 'pendencias'] })
    function carregar() {
      janela.setLoading('Carregando...')
      Iza.api.get('/produtos', { termo: janela.down('#termo').getValue().trim() }).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success && resposta.status.code !== 204)
          return Iza.api.falha(resposta, 'Erro ao carregar os produtos.')
        store.loadData(resposta.body || [])
        var todos = resposta.body || []
        var revisar = todos.filter(function (p) { return !p.habilitado }).length
        janela.down('#total').setText(todos.length + ' produto(s) · ' + (todos.length - revisar) + ' habilitado(s)' + (revisar ? ' · <b style="color:#b26a00">' + revisar + ' para revisar</b>' : ''))
      })
    }
    function filtrar(so) {
      store.clearFilter()
      if (so) store.filterBy(function (r) { return !r.get('habilitado') })
    }
    // os selecionados de uma vez (Ctrl ou Shift + clique); os que ainda têm pendência ficam, com o motivo
    function habilitar() {
      var ids = janela.down('grid').getSelection().map(function (r) { return r.get('id') })
      if (!ids.length)
        return Ext.Msg.alert('Atenção', 'Selecione um ou mais produtos na lista.')
      janela.setLoading('Habilitando...')
      Iza.api.post('/produtos/habilitados', { ids: ids }).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao habilitar.')
        var b = resposta.body
        if (b.habilitados)
          Ext.toast(b.habilitados + ' produto(s) habilitado(s)', null, 'br')
        if (b.pendentes.length)
          Ext.Msg.alert('Ainda não habilitados', b.pendentes.slice(0, 10).map(function (x) { return '<b>' + Iza.fmt.html(x.nome) + '</b>: falta ' + Iza.fmt.html(x.motivo) }).join('<br>')
            + (b.pendentes.length > 10 ? '<br>e mais ' + (b.pendentes.length - 10) : ''))
        carregar()
      })
    }
    var janela = Iza.desktop.janela({
      title: 'Produtos', iconCls: 'iza-ico-janela', width: 1000, height: 540, layout: 'border',
      items: [
        {
          region: 'north', xtype: 'container', padding: '8 10 4 10', cls: 'iza-filtro', layout: { type: 'hbox', align: 'middle' },
          items: [
            {
              xtype: 'textfield', itemId: 'termo', fieldLabel: 'Descrição ou SKU', labelWidth: 120, width: 480,
              listeners: { specialkey: function (_c, e) { if (e.getKey() === e.ENTER) carregar() } },
            },
            { xtype: 'button', text: 'Buscar', iconCls: 'iza-ico-buscar', margin: '0 0 0 8', handler: carregar },
            { xtype: 'checkbox', itemId: 'revisar', boxLabel: 'Só para revisar', margin: '0 0 0 16', listeners: { change: function (_c, v) { filtrar(v) } } },
          ],
        },
        {
          region: 'center', xtype: 'grid', store: store, columnLines: true, selModel: { mode: 'MULTI' },
          emptyText: '<div style="padding:16px;color:#888">Nenhum produto aqui. Os novos chegam pela nota de compra ou por Novo.</div>',
          tbar: [
            { text: 'Novo', iconCls: 'iza-ico-novo', handler: function () { formulario(null, carregar) } },
            {
              text: 'Alterar', iconCls: 'iza-ico-alterar', handler: function () {
                var r = janela.down('grid').getSelection()[0]
                if (!r)
                  return Ext.Msg.alert('Atenção', 'Selecione um produto na lista.')
                formulario(r.getData(), carregar)
              },
            },
            { text: 'Habilitar', iconCls: 'iza-ico-gravar', tooltip: 'Libera para vender os selecionados', handler: habilitar },
            '-',
            {
              text: 'Repor estoque', iconCls: 'iza-ico-receber', tooltip: 'Traz do depósito para a loja', handler: function () {
                var r = janela.down('grid').getSelection()[0]
                if (!r)
                  return Ext.Msg.alert('Atenção', 'Selecione um produto na lista.')
                repor(r.getData(), carregar)
              },
            },
            {
              text: 'Histórico', iconCls: 'iza-ico-detalhar', tooltip: 'As transferências deste produto', handler: function () {
                var r = janela.down('grid').getSelection()[0]
                if (!r)
                  return Ext.Msg.alert('Atenção', 'Selecione um produto na lista.')
                Iza.transferencias.abrir({ id: r.get('id'), nome: r.get('nome') })
              },
            },
          ],
          columns: [
            { text: 'SKU', dataIndex: 'sku', width: 130, renderer: Iza.fmt.html },
            { text: 'Descrição', dataIndex: 'nome', flex: 1, minWidth: 220, renderer: Iza.fmt.html },
            { text: 'Un.', dataIndex: 'unidade', width: 50 },
            { text: 'Preço de venda', dataIndex: 'preco', width: 110, align: 'right', renderer: function (v) { return '<b>' + Iza.fmt.real(v) + '</b>' } },
            {
              text: 'Estoque', dataIndex: 'estoque', width: 75, align: 'right', tooltip: 'O que há na loja. Em vermelho: abaixo do mínimo',
              sorter: function (a, b) { return a.get('estoque').atual - b.get('estoque').atual },
              renderer: function (e, meta) {
                if (e.minimo) meta.tdAttr = 'data-qtip="Mínimo: ' + Iza.fmt.quantidade(e.minimo) + '"'
                return e.atual < 0 || e.atual < e.minimo ? '<b style="color:#c0392b">' + Iza.fmt.quantidade(e.atual) + '</b>' : Iza.fmt.quantidade(e.atual)
              },
            },
            { text: 'NCM', width: 85, renderer: function (_v, _m, r) { return Iza.fmt.html((r.get('fiscal') || {}).ncm) } },
            {
              text: 'Para vender', dataIndex: 'pendencias', width: 210,
              renderer: function (v, _m, r) {
                if (v && v.length)
                  return '<span style="color:#b26a00">Falta: ' + Iza.fmt.html(v.join(', ')) + '</span>'
                return r.get('habilitado') ? '<b style="color:#2a7d3b">Habilitado</b>' : '<span style="color:#b26a00">Revisar e habilitar</span>'
              },
            },
          ],
          listeners: { itemdblclick: function (_g, r) { formulario(r.getData(), carregar) } },
          bbar: ['->', { xtype: 'tbtext', itemId: 'total', text: '' }],
        },
      ],
    })
    aberta = janela
    carregar()
    return janela
  }

  // repor: uma linha por compra com saldo no depósito, a que vence antes primeiro (sem validade: a mais antiga). Digita na unidade de lá (1 CX) e vê quanto entra (27 UN)
  function repor(p, depois) {
    var produto = null
    var store = Ext.create('Ext.data.Store', { fields: ['item', 'nota', 'emissao', 'fornecedor', 'mercadoria', 'unidade', 'fracionada', 'preco', 'saldo', 'fator', 'lote', { name: 'quantidade', defaultValue: null }] })
    var qtd = Iza.fmt.quantidade
    var un = function (u) { return ' <span style="color:#777">' + Iza.fmt.html(u) + '</span>' }
    var tela = Ext.getBody().getViewSize()
    var janela = Ext.create('Ext.window.Window', {
      title: 'Repor estoque', iconCls: 'iza-ico-janela', modal: true, constrain: true, layout: 'border',
      width: Math.min(740, tela.width - 20), height: Math.min(340, tela.height - 50),
      items: [
        { region: 'north', xtype: 'component', itemId: 'cabecalho', padding: '6 10', style: 'background:#f3f6fa;border-bottom:1px solid #d5dde8' },
        {
          region: 'center', xtype: 'grid', store: store, columnLines: true, sortableColumns: false,
          plugins: { ptype: 'cellediting', clicksToEdit: 1 },
          viewConfig: { markDirty: false },
          columns: [
            { text: 'Compra', dataIndex: 'emissao', width: 85, renderer: Iza.fmt.data },
            {
              text: 'Fornecedor', dataIndex: 'fornecedor', flex: 1, minWidth: 150,
              renderer: function (v, meta, r) {
                meta.tdAttr = 'data-qtip="' + Ext.String.htmlEncode(Iza.fmt.html(r.get('mercadoria')) + '<br>nota nº ' + r.get('nota')) + '"'
                return Iza.fmt.html(v)
              },
            },
            {
              text: 'Validade', dataIndex: 'lote', width: 85,
              renderer: function (v, meta) {
                if (v && v.numero)
                  meta.tdAttr = 'data-qtip="' + Ext.String.htmlEncode('lote ' + Iza.fmt.html(v.numero)) + '"'
                return Iza.fmt.validade(v && v.validade)
              },
            },
            { text: 'Preço', dataIndex: 'preco', width: 70, align: 'right', renderer: Iza.fmt.real },
            { text: 'No depósito', dataIndex: 'saldo', width: 95, align: 'right', renderer: function (v, _m, r) { return qtd(v) + un(r.get('unidade')) } },
            {
              text: 'Transferir ✎', dataIndex: 'quantidade', width: 100, align: 'right',
              editor: { xtype: 'numberfield', minValue: 0, hideTrigger: true, selectOnFocus: true },
              renderer: function (v, meta, r) {
                meta.style = 'background:#fffbe6'
                return v ? '<b>' + qtd(v) + '</b>' + un(r.get('unidade')) : ''
              },
            },
            {
              text: 'Entra na loja', width: 105, align: 'right',
              renderer: function (_v, _m, r) { return r.get('quantidade') ? '<b style="color:#2a7d3b">+ ' + qtd(r.get('quantidade') * r.get('fator')) + '</b>' + un(produto.unidade) : '' },
            },
          ],
          listeners: {
            // o campo aceita até o saldo da compra; caixa e unidade, só inteiras
            beforeedit: function (editor, ctx) {
              var campo = ctx.column.getEditor(ctx.record)
              campo.setMaxValue(ctx.record.get('saldo'))
              campo.decimalPrecision = ctx.record.get('fracionada') ? 3 : 0
              campo.allowDecimals = !!ctx.record.get('fracionada')
            },
            edit: function (_e, ctx) {
              ctx.view.refreshNode(ctx.record)
              somar()
            },
          },
        },
      ],
      buttons: [
        { xtype: 'component', itemId: 'resultado', flex: 1 },
        { text: 'Transferir', itemId: 'transferir', iconCls: 'iza-ico-gravar', disabled: true, handler: function () { transferir() } },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })

    function somar() {
      var entra = 0
      store.each(function (r) { entra += (r.get('quantidade') || 0) * r.get('fator') })
      janela.down('#transferir').setDisabled(!(entra > 0))
      janela.down('#resultado').setHtml(entra > 0 ? 'Na loja: ' + qtd(produto.estoque.atual) + ' + ' + qtd(entra) + ' = <b>' + qtd(produto.estoque.atual + entra) + ' ' + Iza.fmt.html(produto.unidade) + '</b>' : '')
    }

    function transferir() {
      var itens = []
      store.each(function (r) { if (r.get('quantidade') > 0) itens.push({ item: r.get('item'), quantidade: r.get('quantidade') }) })
      janela.setLoading('Transferindo...')
      Iza.api.post('/produtos/' + p.id + '/reposicao', { itens: itens }).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao repor o estoque.')
        janela.destroy()
        Ext.toast('Estoque reposto: ' + qtd(resposta.body.estoque.atual) + ' ' + Iza.fmt.html(resposta.body.unidade) + ' na loja', null, 'br')
        if (depois) depois()
      })
    }

    Iza.api.get('/produtos/' + p.id + '/reposicao').then(function (resposta) {
      if (!resposta.success)
        return Iza.api.falha(resposta, 'Erro ao consultar o depósito.')
      if (!resposta.body.lotes.length)
        return Ext.Msg.alert('Repor estoque', Iza.fmt.html(resposta.body.aviso) + '.')
      produto = resposta.body.produto
      janela.show()
      janela.down('#cabecalho').setHtml('<b>' + Iza.fmt.html(produto.nome) + '</b> · na loja: <b>' + qtd(produto.estoque.atual) + ' ' + Iza.fmt.html(produto.unidade) + '</b>')
      store.loadData(resposta.body.lotes)
      // já abre na quantidade da primeira que não está vencida
      var hoje = Ext.Date.format(new Date(), 'Y-m-d')
      var primeira = store.findBy(function (r) { var l = r.get('lote'); return !(l && l.validade && l.validade < hoje) })
      if (primeira >= 0)
        Ext.defer(function () { if (!janela.destroyed) janela.down('grid').getPlugins()[0].startEdit(primeira, 5) }, 200)
    })
  }

  function formulario(p, depois) {
    var janela = Ext.create('Ext.window.Window', {
      title: p ? 'Alterar produto' : 'Novo produto', iconCls: 'iza-ico-janela', modal: true, constrain: true, width: 520, bodyPadding: 8,
      items: [ficha()],
      buttons: [
        { text: 'Gravar', iconCls: 'iza-ico-gravar', handler: function () { gravar() } },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })
    function gravar() {
      var dados = ler(janela)
      if (!dados.nome)
        return Ext.Msg.alert('Atenção', 'Informe a descrição.')
      janela.setLoading('Gravando...')
      var chamada = p ? Iza.api.put('/produtos/' + p.id, dados) : Iza.api.post('/produtos', dados)
      chamada.then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao gravar o produto.')
        janela.destroy()
        Ext.toast('Produto gravado', null, 'br')
        if (depois) depois()
      })
    }
    janela.show()
    preencher(janela, p)
    janela.down('#pNome').focus(false, 100)
  }

  Iza.desktop.registrar('produtos', abrir)
  return { abrir: abrir, ficha: ficha, preencher: preencher, ler: ler, travar: travar }
})()
