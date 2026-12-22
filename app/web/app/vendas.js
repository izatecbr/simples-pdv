// Comercialização › Vendas (núcleo novo): as vendas do autoatendimento, da mais recente, com a situação da NFC-e. A nota
// que não saiu (SEFAZ fora, rejeitada) é emitida de novo aqui
window.Iza = window.Iza || {}

Iza.vendas = (function () {
  var aberta = null
  var MEIO = { PIX: 'Pix', DEBITO: 'Débito', CREDITO: 'Crédito', TICKET: 'Ticket' }
  var SITUACAO = {
    AU: ['#1e6b33', '#dff3e4', 'Autorizada'], PE: ['#8a5a00', '#fff0cf', 'Sem resposta'], RJ: ['#a32020', '#fde0e0', 'Rejeitada'],
    DN: ['#a32020', '#fde0e0', 'Denegada'], NE: ['#555', '#e8eaed', 'Não emitida'],
  }
  var iso = function (d) { return d ? Ext.Date.format(d, 'Y-m-d') : null }
  var dataHora = function (v) { return v ? Iza.fmt.data(v) + ' ' + v.slice(11, 16) : '' }
  var dica = function (meta, texto) { if (texto) meta.tdAttr = 'data-qtip="' + Ext.String.htmlEncode(texto) + '"' }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      aberta.toFront()
      aberta.carregar()
      return aberta
    }
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'registro', 'meio', 'total', 'nota', 'itens'] })
    var campo = function (id) { return janela.down('#' + id) }

    function carregar() {
      if (!campo('de').isValid() || !campo('ate').isValid())
        return Ext.Msg.alert('Atenção', 'Confira as datas.')
      janela.setLoading('Carregando...')
      Iza.api.get('/vendas', { de: iso(campo('de').getValue()), ate: iso(campo('ate').getValue()) }).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar as vendas.')
        store.loadData(resposta.body.vendas)
        var semNota = store.getRange().filter(function (r) { return (r.get('nota') || {}).status !== 'AU' }).length
        campo('total').setText((resposta.body.completo ? '' : '<span style="color:#b26a00">Só as mais recentes: diminua o período · </span>')
          + store.getCount() + ' venda(s) · <b>R$ ' + Iza.fmt.real(store.sum('total')) + '</b>'
          + (semNota ? ' · <span style="color:#a32020">' + semNota + ' sem nota autorizada</span>' : ''))
      })
    }

    function emitir() {
      var r = janela.down('grid').getSelection()[0]
      if (!r)
        return Ext.Msg.alert('Atenção', 'Selecione uma venda na lista.')
      if ((r.get('nota') || {}).status === 'AU')
        return Ext.Msg.alert('Atenção', 'A nota desta venda já foi autorizada.')
      janela.setLoading('Emitindo a nota...')
      Iza.api.post('/vendas/' + r.get('id') + '/nota', {}).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao emitir a nota.')
        var n = resposta.body.nota
        carregar()
        if (n.status === 'AU')
          Ext.toast('NFC-e nº ' + n.numero + ' autorizada', null, 'br')
        else
          Ext.Msg.alert('Nota não autorizada', Iza.fmt.html(n.motivo))
      })
    }

    var janela = Iza.desktop.janela({
      title: 'Vendas', iconCls: 'iza-ico-janela', width: 1000, height: 500, layout: 'border',
      items: [
        {
          region: 'north', xtype: 'container', padding: '8 10 4 10', cls: 'iza-filtro', layout: { type: 'hbox', align: 'middle' },
          items: [
            { xtype: 'izadata', itemId: 'de', fieldLabel: 'De', labelWidth: 22, width: 140, emptyText: 'início', value: new Date() },
            { xtype: 'izadata', itemId: 'ate', fieldLabel: 'até', labelWidth: 24, width: 142, margin: '0 0 0 8', emptyText: 'hoje', value: new Date() },
            { xtype: 'button', text: 'Buscar', iconCls: 'iza-ico-buscar', margin: '0 0 0 8', handler: carregar },
          ],
        },
        {
          region: 'center', xtype: 'grid', store: store, columnLines: true,
          emptyText: '<div style="padding:16px;color:#888">Nenhuma venda neste período.</div>',
          tbar: [{ text: 'Emitir nota', iconCls: 'iza-ico-gravar', tooltip: 'Para a venda que ficou sem a nota autorizada', handler: emitir }],
          columns: [
            { text: 'Venda', dataIndex: 'id', width: 60, align: 'right' },
            { text: 'Data', dataIndex: 'registro', width: 120, renderer: dataHora },
            {
              text: 'Itens', dataIndex: 'itens', flex: 1, minWidth: 180,
              renderer: function (v, meta) {
                var linhas = v.map(function (i) { return Iza.fmt.quantidade(i.quantidade) + ' x ' + Iza.fmt.html(i.nome) })
                dica(meta, linhas.join('<br>'))
                return linhas.join(', ')
              },
            },
            { text: 'Pagamento', dataIndex: 'meio', width: 85, renderer: function (v) { return MEIO[v] || Iza.fmt.html(v) } },
            { text: 'Total', dataIndex: 'total', width: 85, align: 'right', renderer: function (v) { return '<b>' + Iza.fmt.real(v) + '</b>' } },
            {
              text: 'NFC-e', dataIndex: 'nota', width: 110,
              renderer: function (n, meta) {
                var x = SITUACAO[(n && n.status) || 'NE']
                dica(meta, Iza.fmt.html((n && n.motivo) || ''))
                return '<span style="display:inline-block;padding:1px 8px;border-radius:9px;font-weight:bold;color:' + x[0] + ';background:' + x[1] + '">' + x[2] + '</span>'
              },
            },
            {
              text: 'Nº / Série', dataIndex: 'nota', width: 110,
              renderer: function (n) { return n && n.numero ? n.numero + ' / ' + Iza.fmt.html(n.serie) + (n.ambiente === 'H' ? ' <span style="color:#b26a00">teste</span>' : '') : '' },
            },
            { text: 'Chave de acesso', dataIndex: 'nota', width: 310, renderer: function (n) { return Iza.fmt.html(n && n.chave) } },
          ],
          bbar: ['->', { xtype: 'tbtext', itemId: 'total', text: '' }],
        },
      ],
    })
    janela.carregar = carregar
    aberta = janela
    carregar()
    return janela
  }

  Iza.desktop.registrar('vendas', abrir)
  return { abrir: abrir }
})()
