// Aquisição › Transferências (núcleo novo): o histórico do Repor estoque, da mais recente. Período e produto são opcionais:
//   um intervalo = tudo o que foi transferido nele; um produto sem datas = a história toda dele.
// Pelo menu abre no mês atual; pelo Histórico de Produtos, no produto e sem datas: Iza.transferencias.abrir({ id, nome })
window.Iza = window.Iza || {}

Iza.transferencias = (function () {
  var aberta = null
  var qtd = function (v) { return Iza.fmt.quantidade(v || 0) }
  var un = function (u) { return ' <span style="color:#777">' + Iza.fmt.html(u) + '</span>' }
  var dataHora = function (v) { return v ? v.slice(8, 10) + '/' + v.slice(5, 7) + '/' + v.slice(0, 4) + ' ' + v.slice(11, 16) : '' }
  var iso = function (d) { return d ? Ext.Date.format(d, 'Y-m-d') : null }

  function abrir(produto) {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      aberta.toFront()
      if (produto)
        aberta.filtrar(produto)
      return aberta
    }
    var store = Ext.create('Ext.data.Store', {
      fields: ['id', 'registro', 'produto', 'produtoNome', 'produtoUnidade', 'fornecedor', 'mercadoria', 'unidade', 'nota', 'quantidade', 'fator', 'entrada', 'preco', 'loteNumero', 'loteValidade'],
    })
    var produtos = Ext.create('Ext.data.Store', { fields: ['id', 'nome', 'sku'] })
    var hoje = new Date()
    var campo = function (id) { return janela.down('#' + id) }

    function carregar() {
      if (!campo('de').isValid() || !campo('ate').isValid())
        return Ext.Msg.alert('Atenção', 'Confira as datas.')
      janela.setLoading('Carregando...')
      Iza.api.get('/transferencias', { de: iso(campo('de').getValue()), ate: iso(campo('ate').getValue()), produto: campo('produto').getValue() }).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar as transferências.')
        store.loadData(resposta.body.transferencias)
        // com um produto só, dá para somar o que entrou na loja (as unidades são as mesmas)
        var um = campo('produto').getValue() && store.getCount()
        campo('total').setText((resposta.body.completo ? '' : '<span style="color:#b26a00">Só as mais recentes: diminua o período · </span>')
          + store.getCount() + ' transferência(s)' + (um ? ' · entrou na loja: <b>' + qtd(Math.round(store.sum('entrada') * 1000) / 1000) + ' ' + Iza.fmt.html(store.getAt(0).get('produtoUnidade')) + '</b>' : ''))
      })
    }
    function periodo(de, ate) {
      campo('de').setValue(de)
      campo('ate').setValue(ate)
    }

    var janela = Iza.desktop.janela({
      title: 'Transferências', iconCls: 'iza-ico-janela', width: 980, height: 500, layout: 'border',
      items: [
        {
          region: 'north', xtype: 'container', padding: '8 10 4 10', cls: 'iza-filtro', layout: { type: 'hbox', align: 'middle' },
          items: [
            { xtype: 'datefield', itemId: 'de', fieldLabel: 'De', labelWidth: 22, width: 140, format: 'd/m/Y', emptyText: 'início', value: produto ? null : Ext.Date.getFirstDateOfMonth(hoje) },
            { xtype: 'datefield', itemId: 'ate', fieldLabel: 'até', labelWidth: 24, width: 142, margin: '0 0 0 8', format: 'd/m/Y', emptyText: 'hoje', value: produto ? null : hoje },
            {
              xtype: 'combo', itemId: 'produto', fieldLabel: 'Produto', labelWidth: 55, flex: 1, maxWidth: 420, margin: '0 0 0 12', store: produtos, queryMode: 'local',
              displayField: 'nome', valueField: 'id', anyMatch: true, forceSelection: true, minChars: 1, emptyText: 'todos',
              listConfig: { getInnerTpl: function () { return '{nome:htmlEncode} <span style="color:#888">{sku:htmlEncode}</span>' } },
              triggers: { limpar: { cls: 'x-form-clear-trigger', tooltip: 'Todos os produtos', handler: function () { this.clearValue(); carregar() } } },
              listeners: { select: function () { carregar() } },
            },
            { xtype: 'button', text: 'Buscar', iconCls: 'iza-ico-buscar', margin: '0 0 0 8', handler: carregar },
          ],
        },
        {
          region: 'center', xtype: 'grid', store: store, columnLines: true,
          emptyText: '<div style="padding:16px;color:#888">Nenhuma transferência neste filtro. Elas nascem em Produtos › Repor estoque.</div>',
          tbar: [
            { text: 'Hoje', handler: function () { periodo(new Date(), new Date()); carregar() } },
            { text: 'Este mês', handler: function () { periodo(Ext.Date.getFirstDateOfMonth(new Date()), new Date()); carregar() } },
            { text: 'Todo o período', handler: function () { periodo(null, null); carregar() } },
          ],
          columns: [
            { text: 'Data', dataIndex: 'registro', width: 120, renderer: dataHora },
            { text: 'Produto', dataIndex: 'produtoNome', flex: 1, minWidth: 180, renderer: Iza.fmt.html },
            { text: 'Saiu do depósito', dataIndex: 'quantidade', width: 115, align: 'right', renderer: function (v, _m, r) { return qtd(v) + un(r.get('unidade')) } },
            { text: 'Entrou na loja', dataIndex: 'entrada', width: 105, align: 'right', renderer: function (v, _m, r) { return '<b style="color:#2a7d3b">+ ' + qtd(v) + '</b>' + un(r.get('produtoUnidade')) } },
            {
              text: 'Origem', dataIndex: 'fornecedor', flex: 1, minWidth: 180,
              renderer: function (v, meta, r) {
                meta.tdAttr = 'data-qtip="' + Ext.String.htmlEncode(Iza.fmt.html(r.get('mercadoria')) + '<br>fator ' + qtd(r.get('fator'))) + '"'
                return 'Nota ' + r.get('nota') + ' <span style="color:#777">· ' + Iza.fmt.html(v) + '</span>'
              },
            },
            { text: 'Lote', dataIndex: 'loteNumero', width: 90, renderer: Iza.fmt.html },
            { text: 'Validade', dataIndex: 'loteValidade', width: 85, renderer: Iza.fmt.validade },
            { text: 'Custo', width: 80, align: 'right', tooltip: 'O valor transferido, pelo preço da nota', renderer: function (_v, _m, r) { return Iza.fmt.real(r.get('quantidade') * r.get('preco')) } },
          ],
          bbar: ['->', { xtype: 'tbtext', itemId: 'total', text: '' }],
        },
      ],
    })
    // o histórico de um produto: sem datas
    janela.filtrar = function (p) {
      if (!produtos.getById(p.id))
        produtos.add(p)
      periodo(null, null)
      campo('produto').setValue(p.id)
      carregar()
    }
    aberta = janela
    Iza.api.get('/produtos').then(function (resposta) {
      if (janela.destroyed) return
      produtos.loadData(resposta.body || [])
      if (produto)
        janela.filtrar(produto)
    })
    if (!produto)
      carregar()
    return janela
  }

  // pelo menu vem sem argumento
  Iza.desktop.registrar('transferencias', function () { return abrir() })
  return { abrir: abrir }
})()
