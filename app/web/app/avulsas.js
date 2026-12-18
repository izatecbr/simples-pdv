// Entradas › Avulsas (Simples PDV): entrada no estoque sem nota e sem financeiro (operação E, movimento I). Ex.: acerto
// de contagem, mercadoria recebida sem NF, devolução. O saldo sobe na hora. Só aparecem produtos que controlam estoque
window.Iza = window.Iza || {}

Iza.avulsas = (function () {
  var aberta = null
  var sigla = function (u) { var x = Iza.unidade(u && u.id ? u.id : u); return x ? x.sigla : '' }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var store = Iza.api.storePaginado('/aquisicoes/entradas',
      ['id', 'localizador', 'dia', 'hora', 'fornecedor', 'documento', 'observacao', 'itens', 'status'], null, 25)
    var carregar = function () { store.loadPage(1) }
    var selecionada = function () { return janela.down('grid').getSelection()[0] }

    var janela = Iza.desktop.janela({
      title: 'Entradas Avulsas',
      iconCls: 'iza-ico-janela',
      width: 980,
      height: 560,
      layout: 'fit',
      items: [{
        xtype: 'grid', store: store, columnLines: true,
        tbar: [
          { text: 'Nova entrada', iconCls: 'iza-ico-novo', handler: function () { nova(carregar) } },
          { text: 'Ver itens', itemId: 'ver', iconCls: 'iza-ico-detalhar', disabled: true, handler: function () { detalhe(selecionada().getData()) } },
          '->', { text: 'Atualizar', iconCls: 'iza-ico-buscar', handler: carregar },
        ],
        columns: [
          { text: 'Data', dataIndex: 'dia', width: 130, renderer: function (d, _m, r) { return Iza.fmt.data(d) + ' ' + String(r.get('hora') || '').slice(0, 5) } },
          { text: 'Localizador', dataIndex: 'localizador', width: 110 },
          { text: 'Fornecedor', dataIndex: 'fornecedor', flex: 2, renderer: function (v) { return v ? Iza.fmt.html(v) : '<span style="color:#999">—</span>' } },
          { text: 'Documento', dataIndex: 'documento', width: 120, renderer: Iza.fmt.html },
          { text: 'Itens', dataIndex: 'itens', width: 70, align: 'right' },
          { text: 'Observação', dataIndex: 'observacao', flex: 2, renderer: Iza.fmt.html },
        ],
        bbar: { xtype: 'pagingtoolbar', store: store },
        listeners: {
          selectionchange: function (_m, s) { janela.down('#ver').setDisabled(!s[0]) },
          itemdblclick: function (_g, r) { detalhe(r.getData()) },
        },
      }],
    })
    aberta = janela
    carregar()
    return janela
  }

  function nova(depois) {
    var fornecedores = Iza.api.storePaginado('/fornecedores', ['id', 'nome', 'cpfCnpj'], null, 20)
    // só produtos que controlam estoque (a entrada mexe no saldo)
    var produtos = Iza.api.storePaginado('/produtos', ['id', 'nome', 'sku', 'unidade', 'estoque'], function () { return { estoque: true } }, 20)
    var itens = Ext.create('Ext.data.Store', { fields: ['produto', 'nome', 'unidade', 'saldo', 'quantidade'] })

    var janela = Ext.create('Ext.window.Window', {
      title: 'Nova entrada avulsa',
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 760,
      height: 520,
      layout: { type: 'vbox', align: 'stretch' },
      bodyPadding: 10,
      items: [
        {
          xtype: 'container', layout: 'anchor', defaults: { anchor: '100%', labelWidth: 90 },
          items: [
            {
              xtype: 'combo', itemId: 'fornecedor', fieldLabel: 'Fornecedor', store: fornecedores, displayField: 'nome', valueField: 'id',
              queryParam: 'localiza', queryMode: 'remote', minChars: 2, forceSelection: true, emptyText: 'Opcional', triggerAction: 'query',
            },
            {
              xtype: 'container', layout: 'hbox', margin: '0 0 5 0', items: [
                { xtype: 'textfield', itemId: 'documento', fieldLabel: 'Documento', labelWidth: 90, width: 280, maxLength: 20, emptyText: 'Opcional' },
                { xtype: 'textfield', itemId: 'observacao', fieldLabel: 'Observação', labelWidth: 80, flex: 1, margin: '0 0 0 10', emptyText: 'Ex.: acerto de contagem' },
              ],
            },
            {
              xtype: 'container', layout: 'hbox', items: [
                {
                  xtype: 'combo', itemId: 'produto', fieldLabel: 'Produto', labelWidth: 90, flex: 1, store: produtos, displayField: 'nome', valueField: 'id',
                  queryParam: 'localiza', queryMode: 'remote', minChars: 2, forceSelection: true, emptyText: 'Nome ou SKU (só com estoque ativo)...',
                  tpl: Ext.create('Ext.XTemplate', '<ul class="x-list-plain"><tpl for="."><li role="option" class="x-boundlist-item">{nome:htmlEncode} '
                    + '<span style="color:#888">({[Iza.unidade(values.unidade) ? Iza.unidade(values.unidade).sigla : ""]} · saldo {[Iza.fmt.quantidade(values.estoque ? values.estoque.atual : 0)]})</span></li></tpl></ul>'),
                },
                {
                  xtype: 'numberfield', itemId: 'quantidade', fieldLabel: 'Qtd.', labelWidth: 35, width: 140, margin: '0 0 0 10', minValue: 0.001,
                  decimalPrecision: 3, hideTrigger: true, value: 1,
                  listeners: { specialkey: function (_c, e) { if (e.getKey() === e.ENTER) adicionar() } },
                },
                { xtype: 'button', text: 'Adicionar', iconCls: 'iza-ico-novo', margin: '0 0 0 10', handler: function () { adicionar() } },
              ],
            },
          ],
        },
        {
          xtype: 'grid', itemId: 'itens', flex: 1, margin: '8 0 0 0', store: itens, columnLines: true,
          plugins: { ptype: 'cellediting', clicksToEdit: 1 },
          emptyText: 'Adicione os produtos que entraram.',
          columns: [
            { text: 'Produto', dataIndex: 'nome', flex: 1, renderer: Iza.fmt.html },
            { text: 'Un.', dataIndex: 'unidade', width: 60, renderer: sigla },
            { text: 'Saldo atual', dataIndex: 'saldo', width: 100, align: 'right', renderer: Iza.fmt.quantidade },
            {
              text: 'Entra', dataIndex: 'quantidade', width: 100, align: 'right', renderer: function (v) { return '<b>' + Iza.fmt.quantidade(v) + '</b>' },
              editor: { xtype: 'numberfield', minValue: 0.001, decimalPrecision: 3, hideTrigger: true },
            },
            { text: 'Fica', width: 100, align: 'right', renderer: function (_v, _m, r) { return Iza.fmt.quantidade((r.get('saldo') || 0) + (r.get('quantidade') || 0)) } },
          ],
          tbar: [{
            text: 'Remover item', itemId: 'remover', disabled: true,
            handler: function () { itens.remove(janela.down('#itens').getSelection()) },
          }, '->', { xtype: 'tbtext', text: 'Clique na quantidade para ajustar' }],
          listeners: { selectionchange: function (_m, s) { janela.down('#remover').setDisabled(!s.length) } },
        },
      ],
      buttons: [
        { text: 'Lançar entrada', iconCls: 'iza-ico-gravar', handler: function () { gravar() } },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })

    function adicionar() {
      var combo = janela.down('#produto')
      var p = combo.getSelection()
      var quantidade = janela.down('#quantidade').getValue()
      if (!p)
        return Ext.Msg.alert('Atenção', 'Escolha o produto.')
      if (!(quantidade > 0))
        return Ext.Msg.alert('Atenção', 'Informe a quantidade maior que zero.')
      // o mesmo produto de novo soma na linha que já existe
      var linha = itens.findRecord('produto', p.get('id'), 0, false, false, true)
      if (linha)
        linha.set('quantidade', (linha.get('quantidade') || 0) + quantidade)
      else
        itens.add({ produto: p.get('id'), nome: p.get('nome'), unidade: p.get('unidade'), saldo: p.get('estoque') ? p.get('estoque').atual : 0, quantidade: quantidade })
      combo.clearValue()
      janela.down('#quantidade').setValue(1)
      combo.focus(false, 50)
    }

    function gravar() {
      if (!itens.getCount())
        return Ext.Msg.alert('Atenção', 'Adicione ao menos um produto.')
      var lista = []
      itens.each(function (r) { lista.push({ produto: r.get('produto'), quantidade: r.get('quantidade') }) })
      if (lista.some(function (i) { return !(i.quantidade > 0) }))
        return Ext.Msg.alert('Atenção', 'Toda quantidade precisa ser maior que zero.')
      var fornecedor = janela.down('#fornecedor').getValue()
      var requisicao = {
        nominal: fornecedor ? { id: fornecedor } : null,
        documento: (janela.down('#documento').getValue() || '').trim() || null,
        observacao: (janela.down('#observacao').getValue() || '').trim() || null,
        itens: lista,
      }
      Ext.Msg.confirm('Lançar entrada', 'Lançar a entrada de ' + lista.length + ' produto(s)? O estoque sobe agora.', function (b) {
        if (b !== 'yes')
          return
        janela.setLoading('Lançando...')
        Iza.api.post('/aquisicoes/entradas', requisicao).then(function (resposta) {
          janela.setLoading(false)
          if (!resposta.success)
            return Iza.api.falha(resposta, 'Erro ao lançar a entrada.')
          Ext.toast('Entrada ' + ((resposta.body || {}).localizador || '') + ' lançada', null, 'br')
          janela.destroy()
          depois && depois()
        })
      })
    }

    janela.show()
    janela.down('#produto').focus(false, 100)
  }

  // os itens da entrada (a operação completa vem de /operacoes/{id})
  function detalhe(entrada) {
    var itens = Ext.create('Ext.data.Store', { fields: ['nome', 'unidade', 'quantidade'] })
    var janela = Ext.create('Ext.window.Window', {
      title: 'Entrada ' + Iza.fmt.html(entrada.localizador) + ' · ' + Iza.fmt.data(entrada.dia),
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 620,
      height: 420,
      layout: { type: 'vbox', align: 'stretch' },
      bodyPadding: 10,
      items: [
        {
          xtype: 'component', margin: '0 0 8 0',
          html: (entrada.fornecedor ? 'Fornecedor: <b>' + Iza.fmt.html(entrada.fornecedor) + '</b><br>' : '')
            + (entrada.documento ? 'Documento: ' + Iza.fmt.html(entrada.documento) + '<br>' : '')
            + (entrada.observacao ? 'Observação: ' + Iza.fmt.html(entrada.observacao) : ''),
        },
        {
          xtype: 'grid', flex: 1, store: itens, columnLines: true,
          columns: [
            { text: 'Produto', dataIndex: 'nome', flex: 1, renderer: Iza.fmt.html },
            { text: 'Un.', dataIndex: 'unidade', width: 60, renderer: sigla },
            { text: 'Entrou', dataIndex: 'quantidade', width: 100, align: 'right', renderer: Iza.fmt.quantidade },
          ],
        },
      ],
      buttons: [{ text: 'Fechar', handler: function () { janela.destroy() } }],
    })
    janela.show()
    janela.setLoading('Carregando...')
    Iza.api.get('/operacoes/' + entrada.id).then(function (resposta) {
      janela.setLoading(false)
      if (!resposta.success)
        return Iza.api.falha(resposta, 'Erro ao carregar a entrada.')
      itens.loadData(((resposta.body || {}).itens || []).filter(function (i) { return !i.removido }).map(function (i) {
        return { nome: i.produto ? i.produto.nome : '', unidade: i.produto ? i.produto.unidade : null, quantidade: i.quantidade }
      }))
    })
  }

  Iza.desktop.registrar('avulsas', abrir)
  return { abrir: abrir }
})()
