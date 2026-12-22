// Comercialização › Produtos (núcleo novo): o que a loja vende. O SKU (código de barras da unidade) é único. A lista
// mostra o que já está pronto para vender e o que falta (preço, SKU, NCM).
// A ficha (abas Dados e Fiscal) é a mesma do vínculo da mercadoria: Iza.produtos.ficha() / preencher() / ler() / travar()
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
      xtype: 'tabpanel', itemId: 'ficha', plain: true, height: compra ? 205 : 260, deferredRender: false,
      defaults: { bodyPadding: 8, layout: 'anchor', scrollable: 'y', defaults: { anchor: '100%', labelWidth: 140 } },
      items: [
        {
          title: 'Dados',
          items: [
            { xtype: 'textfield', itemId: 'pNome', fieldLabel: 'Descrição *', maxLength: 120, enforceMaxLength: true, emptyText: 'como sai na tela e no cupom' },
            { xtype: 'textfield', itemId: 'pSku', fieldLabel: 'SKU', maxLength: 60, enforceMaxLength: true, emptyText: 'o código de barras que o caixa bipa' },
            combo('pUnidade', 'Unidade de medida *', Iza.UNIDADES.filter(function (u) { return u.cadastro && u.id !== 'DIA' && u.id !== 'HORA' }).map(function (u) { return [u.id, u.sigla + ' - ' + u.legenda] }), { anchor: '60%' }),
            { xtype: 'izamoeda', itemId: 'pPreco', fieldLabel: 'Preço de venda', anchor: '60%', hidden: !!compra },
            { xtype: 'textfield', itemId: 'pCompra', fieldLabel: 'Preço de compra', anchor: '60%', readOnly: true, fieldStyle: 'text-align:right', hidden: !compra },
            { xtype: 'textfield', itemId: 'pSaldo', fieldLabel: 'Saldo', anchor: '60%', readOnly: true, fieldStyle: 'text-align:right', hidden: !compra },
          ],
        },
        {
          title: 'Fiscal',
          items: [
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
      ],
    }
  }

  function preencher(janela, p) {
    p = p || {}
    var f = p.fiscal || {}
    var valores = {
      pNome: p.nome || '', pSku: p.sku || '', pUnidade: p.unidade || 'UN', pPreco: p.preco || 0,
      pNcm: f.ncm || '', pCest: f.cest || '', pOrigem: f.origem || '0', pCsosn: f.csosn || '102', pCfop: f.cfop || '5102',
      pPis: f.pisCst || '99', pCofins: f.cofinsCst || '99', pClass: f.cclasstrib || '000001',
    }
    Ext.Object.each(valores, function (id, v) {
      var c = janela.down('#' + id)
      if (c.isXType('combo') && c.getStore().find('id', v, 0, false, true, true) < 0)
        c.getStore().add({ id: v, nome: v })
      c.setValue(v)
    })
  }

  function ler(janela) {
    var v = function (id) { return janela.down('#' + id).getValue() }
    return {
      nome: (v('pNome') || '').trim(), sku: (v('pSku') || '').trim() || null, unidade: v('pUnidade'), preco: v('pPreco') || 0,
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
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'nome', 'sku', 'unidade', 'preco', 'saldo', 'fiscal', 'pendencias'] })
    function carregar() {
      janela.setLoading('Carregando...')
      Iza.api.get('/produtos', { termo: janela.down('#termo').getValue().trim() }).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success && resposta.status.code !== 204)
          return Iza.api.falha(resposta, 'Erro ao carregar os produtos.')
        store.loadData(resposta.body || [])
        var prontos = store.getRange().filter(function (r) { return !r.get('pendencias').length }).length
        janela.down('#total').setText(store.getCount() + ' produto(s) · ' + prontos + ' pronto(s) para vender')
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
          ],
        },
        {
          region: 'center', xtype: 'grid', store: store, columnLines: true,
          emptyText: '<div style="padding:16px;color:#888">Nenhum produto. Vincule uma mercadoria (Aquisição › Mercadorias) ou use Novo.</div>',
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
          ],
          columns: [
            { text: 'SKU', dataIndex: 'sku', width: 130, renderer: Iza.fmt.html },
            { text: 'Descrição', dataIndex: 'nome', flex: 1, minWidth: 220, renderer: Iza.fmt.html },
            { text: 'Un.', dataIndex: 'unidade', width: 50 },
            { text: 'Preço de venda', dataIndex: 'preco', width: 110, align: 'right', renderer: function (v) { return '<b>' + Iza.fmt.real(v) + '</b>' } },
            { text: 'Saldo', dataIndex: 'saldo', width: 75, align: 'right', renderer: Iza.fmt.quantidade },
            { text: 'NCM', width: 85, renderer: function (_v, _m, r) { return Iza.fmt.html((r.get('fiscal') || {}).ncm) } },
            {
              text: 'Para vender', dataIndex: 'pendencias', width: 210,
              renderer: function (v) {
                return v && v.length ? '<span style="color:#b26a00">Falta: ' + Iza.fmt.html(v.join(', ')) + '</span>' : '<b style="color:#2a7d3b">Pronto</b>'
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
