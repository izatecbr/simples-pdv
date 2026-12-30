// Comercialização › Vendas (núcleo novo): as vendas do autoatendimento, da mais recente, com a situação da NFC-e. A nota
// que não saiu (SEFAZ fora, rejeitada) é emitida de novo aqui. Ver venda (ou dois cliques): o modal com as abas Dados e Nota
window.Iza = window.Iza || {}

Iza.vendas = (function () {
  var aberta = null
  var MEIO = { PIX: 'Pix', DEBITO: 'Débito', CREDITO: 'Crédito', TICKET: 'Ticket' }
  var SITUACAO = {
    AU: ['#1e6b33', '#dff3e4', 'Autorizada'], PE: ['#8a5a00', '#fff0cf', 'Pendente'], RJ: ['#a32020', '#fde0e0', 'Rejeitada'],
    DN: ['#a32020', '#fde0e0', 'Denegada'], NE: ['#555', '#e8eaed', 'Não emitida'],
  }
  var iso = function (d) { return d ? Ext.Date.format(d, 'Y-m-d') : null }
  var dataHora = function (v) { return Iza.fmt.data(v.dia) + ' ' + String(v.hora || '').slice(0, 5) }
  var legenda = function (meio) { return MEIO[meio] || Iza.fmt.html(meio) }
  // dividida em mais de uma forma, mostra quanto foi em cada
  var pagamentos = function (lista) {
    return lista.map(function (p) { return legenda(p.meio) + (lista.length > 1 ? ' ' + Iza.fmt.real(p.valor) : '') }).join(' + ')
  }
  var dica = function (meta, texto) { if (texto) meta.tdAttr = 'data-qtip="' + Ext.String.htmlEncode(texto) + '"' }

  var selo = function (n) {
    var x = SITUACAO[(n && n.status) || 'NE']
    return '<span style="display:inline-block;padding:1px 8px;border-radius:9px;font-weight:bold;color:' + x[0] + ';background:' + x[1] + '">' + x[2] + '</span>'
  }

  // ─── a venda: Dados (o que foi vendido) e Nota (o cupom com o QR Code, ou por que não saiu) ───
  function ver(v) {
    var n = v.nota || {}
    var autorizada = n.status === 'AU'
    var linha = function (rotulo, valor) { return '<div style="margin-bottom:5px"><span style="display:inline-block;width:85px;color:#666">' + rotulo + '</span>' + valor + '</div>' }
    var modal = Ext.create('Ext.window.Window', {
      title: 'Venda ' + v.id, iconCls: 'iza-ico-janela', modal: true, width: 540, height: Math.min(560, Ext.getBody().getViewSize().height - 30), layout: 'fit',
      items: [{
        xtype: 'tabpanel', plain: true, border: false,
        items: [
          {
            title: 'Dados', layout: 'border',
            items: [
              { region: 'north', xtype: 'component', padding: 10, html: linha('Data', dataHora(v)) + linha('Pagamento', pagamentos(v.pagamentos)) + (v.cpf ? linha('CPF na nota', Iza.fmt.cpfCnpj(v.cpf)) : '') + linha('NFC-e', selo(n)) },
              {
                region: 'center', xtype: 'grid', columnLines: true, store: Ext.create('Ext.data.Store', { fields: ['nome', 'quantidade', 'preco', 'total'], data: v.itens }),
                columns: [
                  { text: 'Produto', dataIndex: 'nome', flex: 1, renderer: Iza.fmt.html },
                  { text: 'Qtde', dataIndex: 'quantidade', width: 65, align: 'right', renderer: Iza.fmt.quantidade },
                  { text: 'Preço', dataIndex: 'preco', width: 80, align: 'right', renderer: Iza.fmt.real },
                  { text: 'Total', dataIndex: 'total', width: 85, align: 'right', renderer: Iza.fmt.real },
                ],
                bbar: ['->', { xtype: 'tbtext', text: 'Total: <b>R$ ' + Iza.fmt.real(v.total) + '</b>' }],
              },
            ],
          },
          autorizada
            ? {
              title: 'Nota', layout: 'fit', itemId: 'nota',
              items: [{ xtype: 'component', itemId: 'cupom', autoEl: { tag: 'iframe', style: 'border:0;width:100%;height:100%;background:#fff' } }],
              // o cupom só é buscado quando a aba abre
              listeners: { activate: { single: true, fn: cupom } },
            }
            : { title: 'Nota', bodyPadding: 14, html: selo(n) + '<div style="margin-top:12px;line-height:1.5">' + (Iza.fmt.html(n.motivo) || 'A nota desta venda ainda não foi emitida.') + '</div><div style="margin-top:12px;color:#666">Para tentar de novo: feche e use Emitir nota, na lista.</div>' },
        ],
      }],
      buttons: [
        { text: 'Imprimir', iconCls: 'iza-ico-imprimir', hidden: !autorizada, tooltip: 'Imprimir a NFC-e de novo', handler: imprimir },
        { text: 'Fechar', iconCls: 'iza-ico-cancelar', handler: function () { modal.destroy() } },
      ],
    })
    function imprimir() {
      Iza.danfce.imprimir(v.id).catch(function (e) { Ext.Msg.alert('Atenção', Iza.fmt.html(e.message) + '.') })
    }
    function cupom() {
      var aba = modal.down('#nota')
      aba.setLoading('Buscando o cupom...')
      Iza.danfce.cupom(v.id).then(function (pagina) {
        if (modal.destroyed) return
        aba.setLoading(false)
        aba.down('#cupom').el.dom.srcdoc = pagina
      }).catch(function (e) {
        if (modal.destroyed) return
        aba.setLoading(false)
        aba.down('#cupom').el.dom.srcdoc = '<p style="font:13px sans-serif;padding:12px">' + Iza.fmt.html(e.message) + '. Feche e abra de novo.</p>'
      })
    }
    modal.show()
  }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      aberta.toFront()
      aberta.carregar()
      return aberta
    }
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'dia', 'hora', 'periodo', 'cpf', 'total', 'nota', 'itens', 'pagamentos'] })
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
          listeners: { itemdblclick: function (_g, r) { ver(r.data) } },
          tbar: [{
            text: 'Ver venda', iconCls: 'iza-ico-detalhar', tooltip: 'Os itens e a nota, com o QR Code',
            handler: function () {
              var r = janela.down('grid').getSelection()[0]
              if (!r)
                return Ext.Msg.alert('Atenção', 'Selecione uma venda na lista.')
              ver(r.data)
            },
          }, { text: 'Emitir nota', iconCls: 'iza-ico-gravar', tooltip: 'Para a venda que ficou sem a nota autorizada', handler: emitir }],
          columns: [
            { text: 'Venda', dataIndex: 'id', width: 60, align: 'right' },
            { text: 'Data', dataIndex: 'dia', width: 120, renderer: function (_v, _m, r) { return dataHora(r.data) } },
            { text: 'Pagamento', dataIndex: 'pagamentos', width: 110, renderer: pagamentos },
            { text: 'Total', dataIndex: 'total', width: 85, align: 'right', renderer: function (v) { return '<b>' + Iza.fmt.real(v) + '</b>' } },
            {
              text: 'NFC-e', dataIndex: 'nota', width: 110,
              renderer: function (n, meta) {
                dica(meta, Iza.fmt.html((n && n.motivo) || ''))
                return selo(n)
              },
            },
            {
              text: 'Nº / Série', dataIndex: 'nota', width: 110,
              renderer: function (n) { return n && n.numero ? n.numero + ' / ' + Iza.fmt.html(n.serie) + (n.ambiente === 'H' ? ' <span style="color:#b26a00">teste</span>' : '') : '' },
            },
            { text: 'Chave de acesso', dataIndex: 'nota', flex: 1, minWidth: 310, renderer: function (n) { return Iza.fmt.html(n && n.chave) } },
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
