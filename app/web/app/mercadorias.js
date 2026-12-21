// Aquisição › Mercadorias (núcleo novo): o item como o fornecedor vende (a descrição e o código dele), o estoque, o
// último custo e o vínculo com o produto vendido. Sem vínculo, mostra a sugestão (pelo código de barras da unidade e o
// fator da nota). As janelas de vincular e de criar o produto também servem à conferência da nota (Iza.mercadorias.vincular)
window.Iza = window.Iza || {}

Iza.mercadorias = (function () {
  var aberta = null
  var CAMPOS = ['id', 'fornecedor', 'codigo', 'ean', 'eanUnidade', 'nome', 'unidade', 'custo', 'saldo', 'ncm', 'vinculo']
  var qtd = function (v) { return Iza.fmt.quantidade(v || 0) }

  // a coluna do vínculo: o produto vinculado (com o fator) ou a sugestão, em itálico
  function vinculoHtml(v) {
    if (!v) return ''
    if (!v.sugerido)
      return '<b>' + Iza.fmt.html(v.produtoNome) + '</b> <span style="color:#777">· fator ' + qtd(v.fator) + '</span>'
    if (v.produto)
      return '<span style="color:#b26a00">Sem vínculo</span> <i style="color:#777">· sugestão: ' + Iza.fmt.html(v.produtoNome) + ' (fator ' + qtd(v.fator) + ')</i>'
    return '<span style="color:#b26a00">Sem vínculo</span>'
  }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var store = Ext.create('Ext.data.Store', { fields: CAMPOS })
    var selecionada = function () { return janela.down('grid').getSelection()[0] }
    function carregar() {
      janela.setLoading('Carregando...')
      Iza.api.get('/mercadorias', { termo: janela.down('#termo').getValue().trim(), semVinculo: janela.down('#semVinculo').getValue() }).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success && resposta.status.code !== 204)
          return Iza.api.falha(resposta, 'Erro ao carregar as mercadorias.')
        store.loadData(resposta.body || [])
        var sem = store.getRange().filter(function (r) { return r.get('vinculo') && r.get('vinculo').sugerido }).length
        janela.down('#total').setText(store.getCount() + ' mercadoria(s)' + (sem ? ' · ' + sem + ' sem vínculo' : ''))
      })
    }
    var comSelecao = function (acao) {
      return function () {
        var r = selecionada()
        if (!r)
          return Ext.Msg.alert('Atenção', 'Selecione uma mercadoria na lista.')
        acao(r.getData())
      }
    }

    var janela = Iza.desktop.janela({
      title: 'Mercadorias',
      iconCls: 'iza-ico-janela',
      width: 1100,
      height: 560,
      layout: 'border',
      items: [
        {
          region: 'north', xtype: 'container', padding: '8 10 4 10', cls: 'iza-filtro', layout: { type: 'hbox', align: 'middle' },
          items: [
            {
              xtype: 'textfield', itemId: 'termo', fieldLabel: 'Nome, código, código de barras ou fornecedor', labelWidth: 280, width: 620,
              listeners: { specialkey: function (_c, e) { if (e.getKey() === e.ENTER) carregar() } },
            },
            { xtype: 'button', text: 'Buscar', iconCls: 'iza-ico-buscar', margin: '0 0 0 8', handler: carregar },
            { xtype: 'checkbox', itemId: 'semVinculo', boxLabel: 'Só sem vínculo', margin: '0 0 0 16', listeners: { change: carregar } },
          ],
        },
        {
          region: 'center', xtype: 'grid', store: store, columnLines: true,
          emptyText: '<div style="padding:16px;color:#888">Nenhuma mercadoria. Elas nascem na importação das notas de compra.</div>',
          tbar: [
            { text: 'Vincular a um produto', iconCls: 'iza-ico-alterar', handler: comSelecao(function (m) { vincular(m, carregar) }) },
            { text: 'Criar o produto', iconCls: 'iza-ico-novo', handler: comSelecao(function (m) { criarProduto(m, carregar) }) },
            { text: 'Desfazer o vínculo', iconCls: 'iza-ico-cancelar', handler: comSelecao(function (m) { desvincular(m, carregar) }) },
          ],
          columns: [
            { text: 'Fornecedor', dataIndex: 'fornecedor', width: 140, renderer: Iza.fmt.html },
            { text: 'Código', dataIndex: 'codigo', width: 90, renderer: Iza.fmt.html },
            { text: 'Mercadoria (como o fornecedor descreve)', dataIndex: 'nome', flex: 3, minWidth: 200, renderer: Iza.fmt.html },
            { text: 'Un.', dataIndex: 'unidade', width: 50 },
            { text: 'Cód. barras (unidade)', dataIndex: 'eanUnidade', width: 120 },
            { text: 'Saldo', dataIndex: 'saldo', width: 75, align: 'right', renderer: function (v) { return '<b>' + qtd(v) + '</b>' } },
            { text: 'Último custo', dataIndex: 'custo', width: 95, align: 'right', renderer: function (v) { return v ? Iza.fmt.real(v) : '' } },
            { text: 'Produto (venda)', dataIndex: 'vinculo', flex: 2, minWidth: 180, renderer: vinculoHtml },
          ],
          listeners: { itemdblclick: function (_g, r) { vincular(r.getData(), carregar) } },
          bbar: ['->', { xtype: 'tbtext', itemId: 'total', text: '' }],
        },
      ],
    })
    aberta = janela
    carregar()
    return janela
  }

  // vincular a um produto que existe: a busca começa pelo código de barras da unidade; a sugestão já vem marcada
  function vincular(m, depois) {
    var v = m.vinculo || {}
    var produtos = Ext.create('Ext.data.Store', { fields: ['id', 'nome', 'sku', 'preco'] })
    var buscar = function (termo) {
      return Iza.api.get('/produtos', { termo: termo || '' }).then(function (resposta) { produtos.loadData(resposta.body || []) })
    }
    var janela = Ext.create('Ext.window.Window', {
      title: 'Vincular a um produto', iconCls: 'iza-ico-janela', modal: true, width: 560, bodyPadding: 14, layout: 'anchor',
      defaults: { anchor: '100%', labelWidth: 110 },
      items: [
        { xtype: 'component', margin: '0 0 10 0', html: '<b>' + Iza.fmt.html(m.nome) + '</b><br><span style="color:#777">' + Iza.fmt.html(m.fornecedor) + ' · cód. ' + Iza.fmt.html(m.codigo) + ' · ' + Iza.fmt.html(m.unidade) + '</span>' },
        {
          xtype: 'combo', itemId: 'produto', fieldLabel: 'Produto *', store: produtos, queryMode: 'local', displayField: 'nome', valueField: 'id',
          editable: true, typeAhead: false, anyMatch: true, forceSelection: true, minChars: 1, emptyText: 'busque pelo nome ou código de barras',
          listConfig: { getInnerTpl: function () { return '{nome} <span style="color:#888">{sku}</span>' } },
        },
        { xtype: 'numberfield', itemId: 'fator', fieldLabel: 'Fator *', minValue: 0.001, decimalPrecision: 3, value: v.fator || 1, anchor: '50%' },
        { xtype: 'component', cls: 'iza-dica', margin: '0 0 0 115', html: 'Quantas unidades do produto vêm em 1 ' + Iza.fmt.html(m.unidade) + ' da mercadoria (ex.: 1 caixa com 27: 27).' },
      ],
      buttons: [
        { text: 'Vincular', iconCls: 'iza-ico-gravar', handler: function () { gravar() } },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })
    function gravar() {
      var produto = janela.down('#produto').getValue()
      if (!produto)
        return Ext.Msg.alert('Atenção', 'Escolha o produto.')
      Iza.api.put('/mercadorias/' + m.id + '/conversao', { produto: produto, fator: janela.down('#fator').getValue() }).then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao vincular.')
        janela.destroy()
        Ext.toast('Mercadoria vinculada', null, 'br')
        if (depois) depois()
      })
    }
    janela.show()
    buscar('').then(function () {
      if (janela.destroyed) return
      if (v.produto)
        janela.down('#produto').setValue(v.produto)
    })
  }

  // criar o produto a partir da mercadoria: o nome de venda (começa com o do fornecedor), o preço e o fator
  function criarProduto(m, depois) {
    var v = m.vinculo || {}
    if (v.produto && !v.sugerido)
      return Ext.Msg.alert('Atenção', 'Esta mercadoria já está vinculada a "' + Iza.fmt.html(v.produtoNome) + '". Desfaça o vínculo antes.')
    var janela = Ext.create('Ext.window.Window', {
      title: 'Criar o produto a partir da mercadoria', iconCls: 'iza-ico-janela', modal: true, width: 560, bodyPadding: 14, layout: 'anchor',
      defaults: { anchor: '100%', labelWidth: 130 },
      items: [
        { xtype: 'component', margin: '0 0 10 0', html: '<span style="color:#777">' + Iza.fmt.html(m.fornecedor) + ' · ' + Iza.fmt.html(m.nome) + '</span>' },
        { xtype: 'textfield', itemId: 'nome', fieldLabel: 'Nome de venda *', value: m.nome, maxLength: 120, emptyText: 'como sai na tela e no cupom' },
        { xtype: 'izamoeda', itemId: 'preco', fieldLabel: 'Preço de venda', value: 0, anchor: '60%' },
        { xtype: 'numberfield', itemId: 'fator', fieldLabel: 'Fator *', minValue: 0.001, decimalPrecision: 3, value: v.fator || 1, anchor: '50%' },
        {
          xtype: 'component', cls: 'iza-dica', margin: '4 0 0 0',
          html: 'O código de barras (' + Iza.fmt.html(m.eanUnidade || 'sem') + '), o NCM e o CEST vêm da mercadoria. Fator: quantas unidades vêm em 1 ' + Iza.fmt.html(m.unidade) + '.',
        },
      ],
      buttons: [
        { text: 'Criar e vincular', iconCls: 'iza-ico-gravar', handler: function () { gravar() } },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })
    function gravar() {
      var nome = (janela.down('#nome').getValue() || '').trim()
      if (!nome)
        return Ext.Msg.alert('Atenção', 'Informe o nome de venda.')
      Iza.api.post('/mercadorias/' + m.id + '/produto', { nome: nome, preco: janela.down('#preco').getValue(), fator: janela.down('#fator').getValue() }).then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao criar o produto.')
        janela.destroy()
        Ext.toast('Produto criado e vinculado', null, 'br')
        if (depois) depois()
      })
    }
    janela.show()
    janela.down('#nome').focus(true, 100)
  }

  function desvincular(m, depois) {
    var v = m.vinculo || {}
    if (!v.produto || v.sugerido)
      return Ext.Msg.alert('Atenção', 'Esta mercadoria não está vinculada.')
    Ext.Msg.confirm('Desfazer o vínculo', 'Desvincular "' + Iza.fmt.html(m.nome) + '" de "' + Iza.fmt.html(v.produtoNome) + '"?', function (b) {
      if (b !== 'yes')
        return
      Iza.api.excluir('/mercadorias/' + m.id + '/conversao').then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao desfazer o vínculo.')
        if (depois) depois()
      })
    })
  }

  Iza.desktop.registrar('mercadorias', abrir)
  return { abrir: abrir, vincular: vincular, criarProduto: criarProduto, vinculoHtml: vinculoHtml }
})()
