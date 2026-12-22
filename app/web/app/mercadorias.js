// Aquisição › Mercadorias (núcleo novo): o item como o fornecedor vende (a descrição e o código dele), o estoque, o
// preço de compra, o fiscal da nota e o vínculo com o produto vendido. Só leitura: a única ação é o vínculo, num modal que
// já diz se o produto existe ou traz o novo preenchido. O mesmo modal serve à conferência da nota (Iza.mercadorias.vincular)
window.Iza = window.Iza || {}

Iza.mercadorias = (function () {
  var aberta = null
  var CAMPOS = ['id', 'fornecedor', 'codigo', 'ean', 'eanUnidade', 'nome', 'unidade', 'custo', 'saldo', 'ncm', 'cest', 'cfop', 'cst', 'origem', 'vinculo']
  var qtd = function (v) { return Iza.fmt.quantidade(v || 0) }

  // a coluna do vínculo: o produto vinculado (com o fator) ou a sugestão, em itálico
  function vinculoHtml(v) {
    if (!v) return ''
    if (!v.sugerido)
      return '<b>' + Iza.fmt.html(v.produtoNome) + '</b> <span style="color:#777">· fator ' + qtd(v.fator) + '</span>'
    if (v.produto)
      return '<span style="color:#b26a00">Sem vínculo</span> <i style="color:#777">· já existe: ' + Iza.fmt.html(v.produtoNome) + '</i>'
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
      width: 1240,
      height: 560,
      layout: 'border',
      items: [
        {
          region: 'north', xtype: 'container', padding: '8 10 4 10', cls: 'iza-filtro', layout: { type: 'hbox', align: 'middle' },
          items: [
            {
              xtype: 'textfield', itemId: 'termo', fieldLabel: 'Descrição, código, código de barras ou fornecedor', labelWidth: 280, width: 620,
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
            { text: 'Vincular', iconCls: 'iza-ico-alterar', handler: comSelecao(function (m) { vincular(m, carregar) }) },
            { text: 'Desfazer o vínculo', iconCls: 'iza-ico-cancelar', handler: comSelecao(function (m) { desvincular(m, carregar) }) },
          ],
          columns: [
            { text: 'Fornecedor', dataIndex: 'fornecedor', width: 110, renderer: Iza.fmt.html },
            {
              text: 'SKU',
              columns: [
                { text: 'Fornecedor', dataIndex: 'codigo', width: 85, renderer: Iza.fmt.html },
                { text: 'Embalagem', dataIndex: 'ean', width: 108 },
                { text: 'Unidade', dataIndex: 'eanUnidade', width: 102 },
              ],
            },
            { text: 'Descrição (na nota)', dataIndex: 'nome', flex: 3, minWidth: 150, renderer: Iza.fmt.html },
            { text: 'Un.', dataIndex: 'unidade', width: 40 },
            { text: 'Preço<br>compra', dataIndex: 'custo', tooltip: 'Preço de compra, na unidade da nota', width: 75, align: 'right', renderer: Iza.fmt.real },
            { text: 'Saldo', dataIndex: 'saldo', width: 55, align: 'right', renderer: function (v) { return '<b>' + qtd(v) + '</b>' } },
            {
              text: 'Fiscal (da nota)',
              columns: [
                { text: 'NCM', dataIndex: 'ncm', width: 70 },
                { text: 'CEST', dataIndex: 'cest', width: 62 },
                { text: 'CFOP', dataIndex: 'cfop', width: 46 },
                { text: 'CST', dataIndex: 'cst', width: 40, tooltip: 'CST ou CSOSN do ICMS' },
                { text: 'Orig.', dataIndex: 'origem', width: 42 },
              ],
            },
            { text: 'Produto (venda)', dataIndex: 'vinculo', flex: 2, minWidth: 150, renderer: vinculoHtml },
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

  // o vínculo num passo só. O sistema já diz qual é o caso:
  //   o produto existe (o mesmo código de barras): mostra ele, travado, e só falta confirmar o fator
  //   não existe: a ficha do novo já vem preenchida com o que veio na nota
  // A busca "Produto já cadastrado" troca de um caso para o outro (nota sem código de barras ou com o código errado)
  function vincular(m, depois) {
    var proposta = null
    var escolhido = null
    var novo = null
    var produtos = Ext.create('Ext.data.Store', { fields: ['id', 'nome', 'sku', 'unidade', 'preco', 'saldo', 'fiscal', 'pendencias'] })
    var campo = function (id) { return janela.down('#' + id) }
    var janela = Ext.create('Ext.window.Window', {
      title: 'Vincular a mercadoria a um produto', iconCls: 'iza-ico-janela', modal: true, constrain: true, width: 620, bodyPadding: 12,
      layout: { type: 'vbox', align: 'stretch' },
      items: [
        { xtype: 'component', itemId: 'mercadoria' },
        { xtype: 'component', itemId: 'aviso', margin: '8 0' },
        {
          xtype: 'combo', itemId: 'produto', fieldLabel: 'Produto já cadastrado', labelWidth: 150, store: produtos, queryMode: 'local',
          displayField: 'nome', valueField: 'id', anyMatch: true, forceSelection: true, minChars: 1, emptyText: 'nenhum: será criado um novo',
          listConfig: { getInnerTpl: function () { return '{nome:htmlEncode} <span style="color:#888">{sku:htmlEncode}</span>' } },
          triggers: { limpar: { cls: 'x-form-clear-trigger', tooltip: 'Criar um novo', handler: function () { this.clearValue(); escolher(null) } } },
          listeners: { select: function (_c, r) { escolher(r.getData()) } },
        },
        Iza.produtos.ficha(true),
        {
          xtype: 'container', layout: { type: 'hbox', align: 'middle' }, margin: '10 0 0 0',
          items: [
            { xtype: 'numberfield', itemId: 'fator', fieldLabel: 'Fator *', labelWidth: 60, width: 170, minValue: 0.001, decimalPrecision: 3, listeners: { change: function () { explicar() } } },
            { xtype: 'component', itemId: 'fatorDica', flex: 1, margin: '0 0 0 12' },
          ],
        },
      ],
      buttons: [
        { text: 'Vincular', itemId: 'gravar', iconCls: 'iza-ico-gravar', handler: function () { gravar() } },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })

    function aviso(cor, fundo, html) {
      campo('aviso').setHtml('<div style="padding:8px 10px;border-radius:4px;color:' + cor + ';background:' + fundo + '">' + html + '</div>')
    }

    // 1 CX desta mercadoria = 27 UN do produto (e o custo de cada uma, para ajudar no preço)
    function explicar() {
      var fator = campo('fator').getValue()
      var mm = proposta.mercadoria
      campo('fatorDica').setHtml(fator > 0
        ? '1 ' + Iza.fmt.html(mm.unidade) + ' = <b>' + qtd(fator) + ' ' + Iza.fmt.html(campo('pUnidade').getValue() || '') + '</b>'
          + (mm.custo ? ' <span style="color:#777">· custo de cada: R$ ' + Iza.fmt.real(mm.custo / fator) + '</span>' : '')
        : '<span style="color:#b3261e">A nota não diz quantas unidades vêm em 1 ' + Iza.fmt.html(mm.unidade) + ': informe.</span>')
    }

    // p = o produto que já existe; nulo = o novo
    function escolher(p) {
      // guarda o que foi digitado no novo, para voltar a ele
      if (!escolhido && novo)
        novo = Iza.produtos.ler(janela)
      escolhido = p
      Iza.produtos.preencher(janela, p || novo || proposta.novo)
      novo = novo || proposta.novo
      Iza.produtos.travar(janela, !!p)
      campo('gravar').setText(proposta.vinculada ? 'Gravar' : p ? 'Vincular' : 'Criar e vincular')
      if (!p)
        aviso('#1d4f85', '#e3eefa', proposta.novo.sku
          ? 'Nenhum produto tem o SKU <b>' + Iza.fmt.html(proposta.novo.sku) + '</b>: será criado um <b>novo</b>. Confira a descrição e o fator (o preço de venda é em Produtos).'
          : 'Esta mercadoria veio <b>sem código de barras</b>. Se o produto já existe, escolha na busca; senão, será criado um <b>novo</b>.')
      else {
        var ncm = (p.fiscal || {}).ncm
        var difere = ncm && proposta.mercadoria.ncm && ncm !== proposta.mercadoria.ncm
        aviso('#2a7d3b', '#e3f4e6', (proposta.vinculada && proposta.existente.id === p.id ? 'Já vinculada a <b>' : proposta.existente && proposta.existente.id === p.id
          ? 'Este produto <b>já existe</b> com o mesmo código de barras: <b>' : 'Será vinculada a <b>') + Iza.fmt.html(p.nome) + '</b>. Confira só o fator.'
          + (difere ? '<br><span style="color:#b26a00">O NCM desta nota (' + Iza.fmt.html(proposta.mercadoria.ncm) + ') é diferente do NCM do produto (' + Iza.fmt.html(ncm) + '): fica o do produto. Confira com o contador.</span>' : ''))
      }
      explicar()
    }

    function gravar() {
      var fator = campo('fator').getValue()
      if (!(fator > 0)) {
        campo('fator').focus(true, 50)
        return Ext.Msg.alert('Atenção', 'Informe o fator: quantas unidades do produto vêm em 1 ' + Iza.fmt.html(proposta.mercadoria.unidade) + '.')
      }
      var requisicao = { fator: fator }
      if (escolhido)
        requisicao.produto = escolhido.id
      else {
        requisicao.novo = Iza.produtos.ler(janela)
        if (!requisicao.novo.nome)
          return Ext.Msg.alert('Atenção', 'Informe a descrição do produto.')
      }
      janela.setLoading('Gravando...')
      Iza.api.put('/mercadorias/' + m.id + '/vinculo', requisicao).then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao vincular.')
        janela.destroy()
        Ext.toast(escolhido ? 'Mercadoria vinculada' : 'Produto criado e vinculado', null, 'br')
        if (depois) depois()
      })
    }

    janela.show()
    janela.setLoading('Verificando se o produto já existe...')
    Promise.all([Iza.api.get('/mercadorias/' + m.id + '/vinculo'), Iza.api.get('/produtos')]).then(function (r) {
      if (janela.destroyed) return
      janela.setLoading(false)
      if (!r[0].success) {
        janela.destroy()
        return Iza.api.falha(r[0], 'Erro ao abrir o vínculo.')
      }
      proposta = r[0].body
      produtos.loadData(r[1].body || [])
      var mm = proposta.mercadoria
      campo('mercadoria').setHtml('<b style="font-size:14px">' + Iza.fmt.html(mm.nome) + '</b><br><span style="color:#777">' + Iza.fmt.html(mm.fornecedor)
        + ' · cód. ' + Iza.fmt.html(mm.codigo) + ' · ' + Iza.fmt.html(mm.unidade) + '</span>')
      campo('pCompra').setValue('<b>R$ ' + Iza.fmt.real(mm.custo) + '</b> por ' + Iza.fmt.html(mm.unidade))
      campo('fator').setValue(proposta.fator)
      if (proposta.existente)
        campo('produto').setValue(proposta.existente.id)
      escolher(proposta.existente || null)
      // um SKU digitado que já é de outro produto: passa para ele, em vez de criar repetido
      campo('pSku').on('blur', function (c) {
        var sku = (c.getValue() || '').trim().toUpperCase()
        if (escolhido || !sku)
          return
        var igual = produtos.findRecord('sku', sku, 0, false, false, true)
        if (!igual)
          return
        campo('produto').setValue(igual.get('id'))
        escolher(igual.getData())
        Ext.toast('O SKU ' + Iza.fmt.html(sku) + ' já é de um produto cadastrado', null, 'br')
      })
      campo('pUnidade').on('change', explicar)
      if (!escolhido)
        campo('pNome').focus(true, 100)
    })
  }

  function desvincular(m, depois) {
    var v = m.vinculo || {}
    if (!v.produto || v.sugerido)
      return Ext.Msg.alert('Atenção', 'Esta mercadoria não está vinculada.')
    Ext.Msg.confirm('Desfazer o vínculo', 'Desvincular "' + Iza.fmt.html(m.nome) + '" de "' + Iza.fmt.html(v.produtoNome) + '"?', function (b) {
      if (b !== 'yes')
        return
      Iza.api.excluir('/mercadorias/' + m.id + '/vinculo').then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao desfazer o vínculo.')
        if (depois) depois()
      })
    })
  }

  Iza.desktop.registrar('mercadorias', abrir)
  return { abrir: abrir, vincular: vincular, vinculoHtml: vinculoHtml }
})()
