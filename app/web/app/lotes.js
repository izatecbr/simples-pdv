// Entradas › Lotes e validades (Simples PDV): opcional, por produto e por quantidade. A loja informa depois da entrada
// só o que quer controlar, normalmente no produto de compra (o fardo fechado no depósito, que é o que vence esquecido).
// A soma dos lotes nunca passa do estoque do produto. O saldo é um termômetro: "Atualizar saldos" compara os lotes com
// o estoque atual e baixa o excesso da validade mais próxima (abriu o fardo, o estoque dele caiu e o lote baixa junto).
// Lançado não se altera nem se exclui (o saldo é do estoque): por isso o Novo confirma antes de gravar
window.Iza = window.Iza || {}

Iza.lotes = (function () {
  var aberta = null
  // as faixas do termômetro: vencido (vermelho), vence em até ALERTA dias (laranja), mais que isso (normal)
  var ALERTA = 30
  var COR = { vencido: '#c0392b', alerta: '#b26a00', ok: '#2a7d3b', zerado: '#999' }
  var VER = [
    { id: 'saldo', nome: 'Com saldo' },
    { id: 'vencendo', nome: 'Vencendo em até ' + ALERTA + ' dias' },
    { id: 'vencidos', nome: 'Vencidos com saldo' },
    { id: 'todos', nome: 'Todos (inclusive zerados)' },
  ]

  // dias até a validade (negativo = vencido)
  function dias(iso) {
    var hoje = Ext.Date.clearTime(new Date())
    return Math.round((Ext.Date.parse(iso, 'Y-m-d') - hoje) / 86400000)
  }

  function sigla(u) {
    var x = Iza.unidade(u)
    return x ? x.sigla : ''
  }

  // a legenda das cores da validade (rodapé da tela)
  function legenda() {
    var item = function (cor, texto) { return '<span style="margin-right:12px"><span style="color:' + cor + '">■</span> ' + texto + '</span>' }
    return item(COR.vencido, 'Vencido') + item(COR.alerta, 'Vence em até ' + ALERTA + ' dias')
      + item(COR.ok, 'Mais de ' + ALERTA + ' dias') + item(COR.zerado, 'Zerado')
  }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var store = Ext.create('Ext.data.Store', {
      fields: ['id', 'produto', 'produtoNome', 'unidade', 'estoque', 'codigo', 'fabricacao', 'validade', 'entrada', 'saldo', 'operacao', 'observacao', 'dia'],
    })

    // os filtros da tela (o que mostrar e o texto) sobre a lista carregada
    var filtrar = function () {
      var ver = janela.down('#ver').getValue()
      var texto = (janela.down('#texto').getValue() || '').trim().toLowerCase()
      store.clearFilter()
      store.filterBy(function (r) {
        var d = dias(r.get('validade'))
        var com = r.get('saldo') > 0
        if (ver === 'saldo' && !com) return false
        if (ver === 'vencendo' && !(com && d >= 0 && d <= ALERTA)) return false
        if (ver === 'vencidos' && !(com && d < 0)) return false
        if (texto && (r.get('produtoNome') + ' ' + (r.get('codigo') || '')).toLowerCase().indexOf(texto) < 0) return false
        return true
      })
      janela.down('#total').setText(store.getCount() + ' lote(s)')
    }

    var carregar = function () {
      janela.setLoading('Carregando...')
      Promise.all([Iza.api.get('/produtos/lotes', { todos: true }), Iza.api.get('/produtos/lotes/atualizacao')]).then(function (r) {
        janela.setLoading(false)
        if (!r[0].success)
          return Iza.api.falha(r[0], 'Erro ao listar os lotes.')
        store.loadData(r[0].body || [])
        filtrar()
        var exec = r[1].success && r[1].body ? r[1].body.execucao : null
        janela.down('#atualizado').setText(exec
          ? 'Saldos atualizados em ' + Iza.fmt.data(exec.slice(0, 10)) + ' ' + exec.slice(11, 16)
          : 'Saldos ainda não atualizados')
      })
    }

    var atualizarSaldos = function () {
      janela.setLoading('Conferindo os lotes com o estoque...')
      Iza.api.post('/produtos/lotes/atualizacao', {}).then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao atualizar os saldos.')
        var a = resposta.body || {}
        Ext.Msg.alert('Saldos atualizados', a.baixado
          ? Iza.fmt.quantidade(a.baixado) + ' baixado(s) dos lotes: o estoque caiu (fardo aberto, venda ou perda)'
            + (a.zerados ? ' e ' + a.zerados + ' lote(s) zeraram' : '') + '.'
          : 'Os lotes já batem com o estoque: nada a baixar.')
        carregar()
      })
    }

    var janela = Iza.desktop.janela({
      title: 'Lotes e validades',
      iconCls: 'iza-ico-janela',
      width: 1000,
      height: 540,
      layout: 'border',
      items: [
        {
          region: 'north', xtype: 'form', bodyPadding: '8 10 4 10', border: false, cls: 'iza-filtro',
          layout: { type: 'hbox', align: 'middle' },
          items: [
            {
              xtype: 'combo', itemId: 'ver', fieldLabel: 'Mostrar', labelWidth: 55, width: 270, editable: false,
              queryMode: 'local', displayField: 'nome', valueField: 'id', value: 'saldo', store: { fields: ['id', 'nome'], data: VER },
              listeners: { change: function () { filtrar() } },
            },
            {
              xtype: 'textfield', itemId: 'texto', fieldLabel: 'Produto ou lote', labelWidth: 95, width: 380, margin: '0 0 0 16',
              listeners: { change: { fn: function () { filtrar() }, buffer: 250 } },
            },
          ],
        },
        {
          region: 'center', xtype: 'grid', store: store, columnLines: true,
          emptyText: 'Nenhum lote. Use Novo para informar a validade de um produto que já deu entrada.',
          tbar: [
            { text: 'Novo', iconCls: 'iza-ico-novo', handler: function () { formulario(store, carregar) } },
            '-',
            {
              text: 'Atualizar saldos', iconCls: 'iza-ico-buscar', handler: atualizarSaldos,
              tooltip: 'Confere os lotes com o estoque atual: o que saiu (fardo aberto, venda, perda) baixa da validade mais próxima',
            },
          ],
          columns: [
            { text: 'Produto', dataIndex: 'produtoNome', flex: 2, minWidth: 220, renderer: Iza.fmt.html },
            { text: 'Lote', dataIndex: 'codigo', width: 100, renderer: Iza.fmt.html },
            {
              text: 'Validade', dataIndex: 'validade', width: 215,
              renderer: function (v, _m, r) {
                var d = dias(v)
                var texto = Iza.fmt.data(v)
                if (r.get('saldo') <= 0)
                  return '<span style="color:' + COR.zerado + '">' + texto + '</span>'
                if (d < 0)
                  return '<b style="color:' + COR.vencido + '">' + texto + '</b> <span style="color:' + COR.vencido + '">vencido há ' + (-d) + ' dia(s)</span>'
                if (d <= ALERTA)
                  return '<b style="color:' + COR.alerta + '">' + texto + '</b> <span style="color:' + COR.alerta + '">' + (d === 0 ? 'vence hoje' : 'em ' + d + ' dia(s)') + '</span>'
                return '<span style="color:' + COR.ok + '">' + texto + '</span> <span style="color:#888">em ' + d + ' dia(s)</span>'
              },
            },
            { text: 'Fabricação', dataIndex: 'fabricacao', width: 90, renderer: Iza.fmt.data },
            {
              text: 'Entrada', dataIndex: 'entrada', width: 90, align: 'right',
              renderer: function (v, _m, r) { return Iza.fmt.quantidade(v) + ' ' + sigla(r.get('unidade')) },
            },
            {
              text: 'Saldo', dataIndex: 'saldo', width: 90, align: 'right',
              renderer: function (v, _m, r) { return '<b>' + Iza.fmt.quantidade(v) + '</b> ' + sigla(r.get('unidade')) },
            },
            {
              text: 'Estoque do produto', dataIndex: 'estoque', width: 120, align: 'right',
              renderer: function (v, _m, r) { return '<span style="color:#666">' + Iza.fmt.quantidade(v) + ' ' + sigla(r.get('unidade')) + '</span>' },
            },
            { text: 'Informado em', dataIndex: 'dia', width: 95, renderer: Iza.fmt.data },
            { text: 'Observação', dataIndex: 'observacao', flex: 1, minWidth: 120, renderer: Iza.fmt.html },
          ],
          bbar: [
            { xtype: 'tbtext', itemId: 'atualizado', text: '' },
            '-',
            { xtype: 'tbtext', html: legenda() },
            '->',
            { xtype: 'tbtext', itemId: 'total', text: '' },
          ],
        },
      ],
    })
    aberta = janela
    carregar()
    return janela
  }

  // ─── Novo lote: confere antes de gravar (lançado não se altera nem se exclui) ───
  function formulario(lista, depois) {
    var produtos = Iza.api.storePaginado('/produtos', ['id', 'nome', 'sku', 'unidade', 'estoque'], function () { return { estoque: true } }, 20)
    var iso = function (d) { return d ? Ext.Date.format(d, 'Y-m-d') : null }
    var escolhido = null

    // o estoque do produto e quanto dele já está em lotes (os carregados na tela)
    var resumo = function (id, estoque, unidade) {
      var emLotes = 0
      // todos os carregados, mesmo os escondidos pelo filtro da tela
      ;(lista.getData().getSource() || lista.getData()).each(function (r) {
        if (r.get('produto') === id && r.get('saldo') > 0)
          emLotes += r.get('saldo')
      })
      var u = sigla(unidade)
      janela.down('#resumo').setHtml('<span class="iza-dica">Estoque: <b>' + Iza.fmt.quantidade(estoque) + ' ' + u + '</b>'
        + (emLotes ? ' · em outros lotes: ' + Iza.fmt.quantidade(emLotes) + ' ' + u : '')
        + ' · cabem até <b>' + Iza.fmt.quantidade(Math.max(0, estoque - emLotes)) + ' ' + u + '</b></span>')
    }

    var janela = Ext.create('Ext.window.Window', {
      title: 'Novo lote',
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 560,
      bodyPadding: 12,
      layout: 'anchor',
      defaults: { anchor: '100%', labelWidth: 110 },
      items: [
        {
          xtype: 'combo', itemId: 'produto', fieldLabel: 'Produto *', store: produtos, displayField: 'nome', valueField: 'id',
          queryParam: 'localiza', queryMode: 'remote', minChars: 2, forceSelection: true, emptyText: 'Nome ou SKU (só com estoque ativo)...',
          tpl: Ext.create('Ext.XTemplate', '<ul class="x-list-plain"><tpl for="."><li role="option" class="x-boundlist-item">{nome:htmlEncode} '
            + '<span style="color:#888">({[Iza.unidade(values.unidade) ? Iza.unidade(values.unidade).sigla : ""]} · estoque {[Iza.fmt.quantidade(values.estoque ? values.estoque.atual : 0)]})</span></li></tpl></ul>'),
          listeners: {
            select: function (_c, p) {
              escolhido = p
              resumo(p.get('id'), p.get('estoque') ? p.get('estoque').atual : 0, p.get('unidade'))
              janela.down('#validade').focus(false, 50)
            },
          },
        },
        { xtype: 'component', itemId: 'resumo', margin: '0 0 8 115', html: '<span class="iza-dica">Escolha o produto que já deu entrada.</span>' },
        {
          xtype: 'fieldcontainer', fieldLabel: 'Validade *', layout: 'hbox',
          items: [
            { xtype: 'izadata', itemId: 'validade', width: 140 },
            { xtype: 'izadata', itemId: 'fabricacao', fieldLabel: 'Fabricação', labelWidth: 75, width: 215, margin: '0 0 0 16' },
          ],
        },
        {
          xtype: 'fieldcontainer', fieldLabel: 'Quantidade *', layout: 'hbox',
          items: [
            { xtype: 'numberfield', itemId: 'quantidade', width: 140, minValue: 0, decimalPrecision: 3, hideTrigger: true },
            { xtype: 'textfield', itemId: 'codigo', fieldLabel: 'Lote', labelWidth: 75, width: 215, margin: '0 0 0 16', maxLength: 30, enforceMaxLength: true, emptyText: 'opcional' },
          ],
        },
        { xtype: 'textfield', itemId: 'observacao', fieldLabel: 'Observação', maxLength: 250, enforceMaxLength: true },
      ],
      buttons: [
        { text: 'Gravar', iconCls: 'iza-ico-gravar', handler: gravar },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })
    janela.show()
    janela.down('#produto').focus(false, 100)

    function gravar() {
      var corpo = {
        produto: janela.down('#produto').getValue(),
        validade: iso(janela.down('#validade').getValue()),
        fabricacao: iso(janela.down('#fabricacao').getValue()),
        quantidade: janela.down('#quantidade').getValue(),
        codigo: janela.down('#codigo').getValue().trim(),
        observacao: janela.down('#observacao').getValue().trim(),
      }
      if (!corpo.produto)
        return Ext.Msg.alert('Atenção', 'Escolha o produto.')
      if (!corpo.validade)
        return Ext.Msg.alert('Atenção', 'Informe a validade.')
      if (!corpo.quantidade)
        return Ext.Msg.alert('Atenção', 'Informe a quantidade.')
      // lançado não se altera nem se exclui: confere antes
      var u = escolhido ? sigla(escolhido.get('unidade')) : ''
      Ext.Msg.confirm('Confirmar lote', '<b>' + Iza.fmt.html(escolhido ? escolhido.get('nome') : '') + '</b><br>'
        + Iza.fmt.quantidade(corpo.quantidade) + ' ' + u + ' com validade <b>' + Iza.fmt.data(corpo.validade) + '</b>'
        + (corpo.codigo ? ' (lote ' + Iza.fmt.html(corpo.codigo) + ')' : '')
        + '<br><br>Depois de gravado, o lote não pode ser alterado nem excluído. Confere?', function (b) {
        if (b !== 'yes')
          return
        janela.setLoading('Gravando...')
        Iza.api.post('/produtos/lotes', corpo).then(function (resposta) {
          janela.setLoading(false)
          if (!resposta.success)
            return Iza.api.falha(resposta, 'Erro ao gravar o lote.')
          janela.destroy()
          depois()
        })
      })
    }
  }

  Iza.desktop.registrar('lotes', abrir)
  return { abrir: abrir }
})()
