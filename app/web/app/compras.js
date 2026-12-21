// Aquisição › Notas de compra (núcleo novo): importar o XML da nota (um ou vários arquivos), conferir e concluir.
//   Importada (I): veio pelo XML; o fornecedor e as mercadorias foram encontrados ou criados; o saldo ainda não mexe.
//   Concluída (C): o conferente bateu a nota com o que chegou e concluiu: o saldo das mercadorias subiu e o custo
//   passou a ser o da nota.
// Na conferência, cada item mostra a mercadoria e o vínculo com o produto (vincular ou criar o produto ali mesmo).
// A busca pela chave de acesso na SEFAZ entra quando o certificado da empresa estiver instalado.
window.Iza = window.Iza || {}

Iza.compras = (function () {
  var aberta = null
  var SITUACAO = {
    I: ['#b26a00', '#fff1db', 'Importada'],
    C: ['#2a7d3b', '#e3f4e6', 'Concluída'],
  }
  var etiqueta = function (s) {
    var x = SITUACAO[s] || SITUACAO.I
    return '<span style="display:inline-block;padding:1px 8px;border-radius:9px;font-weight:bold;color:' + x[0] + ';background:' + x[1] + '">' + x[2] + '</span>'
  }
  var qtd = function (v) { return Iza.fmt.quantidade(v || 0) }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'chave', 'numero', 'serie', 'emissao', 'fornecedor', 'fornecedorCnpj', 'total', 'itens', 'semVinculo', 'situacao'] })
    var selecionada = function () { return janela.down('grid').getSelection()[0] }
    function carregar() {
      janela.setLoading('Carregando...')
      Iza.api.get('/aquisicoes').then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success && resposta.status.code !== 204)
          return Iza.api.falha(resposta, 'Erro ao carregar as notas.')
        store.loadData(resposta.body || [])
        var abertas = store.getRange().filter(function (r) { return r.get('situacao') === 'I' }).length
        janela.down('#total').setText(store.getCount() + ' nota(s)' + (abertas ? ' · ' + abertas + ' para conferir' : ''))
      })
    }

    // importar: o seletor de arquivos (um ou vários XML); cada um vai para a API e o resultado aparece no fim
    function importar() {
      var input = document.createElement('input')
      input.type = 'file'
      input.accept = '.xml,text/xml,application/xml'
      input.multiple = true
      input.onchange = function () {
        var arquivos = Array.prototype.slice.call(input.files || [])
        if (!arquivos.length)
          return
        janela.setLoading('Importando ' + arquivos.length + ' nota(s)...')
        var resultados = []
        arquivos.reduce(function (anterior, arquivo) {
          return anterior.then(function () {
            return arquivo.text().then(function (xml) { return Iza.api.post('/aquisicoes/xml', { xml: xml }) }).then(function (resposta) {
              resultados.push('<b>' + Iza.fmt.html(arquivo.name) + '</b>: ' + Iza.fmt.html(resposta.success ? resposta.status.message : (resposta.status && resposta.status.message) || 'erro'))
            })
          })
        }, Promise.resolve()).then(function () {
          janela.setLoading(false)
          carregar()
          Ext.Msg.alert('Importação', resultados.join('<br>'))
        })
      }
      input.click()
    }

    var janela = Iza.desktop.janela({
      title: 'Notas de compra',
      iconCls: 'iza-ico-janela',
      width: 1000,
      height: 540,
      layout: 'fit',
      items: [{
        xtype: 'grid', store: store, columnLines: true,
        emptyText: '<div style="padding:16px;color:#888">Nenhuma nota. Use "Importar XML" para trazer a primeira.</div>',
        tbar: [
          { text: 'Importar XML', iconCls: 'iza-ico-novo', tooltip: 'Um ou vários arquivos XML de NF-e', handler: importar },
          { text: 'Buscar pela chave', iconCls: 'iza-ico-buscar', disabled: true, tooltip: 'Na SEFAZ, com o certificado da empresa: em breve' },
          '-',
          {
            text: 'Conferir', iconCls: 'iza-ico-detalhar', handler: function () {
              var r = selecionada()
              if (!r)
                return Ext.Msg.alert('Atenção', 'Selecione uma nota na lista.')
              conferir(r.get('id'), carregar)
            },
          },
          '->',
          { text: 'Atualizar', iconCls: 'iza-ico-buscar', handler: carregar },
        ],
        columns: [
          { text: 'Emissão', dataIndex: 'emissao', width: 95, renderer: Iza.fmt.data },
          { text: 'Nº / Série', dataIndex: 'numero', width: 95, renderer: function (v, _m, r) { return v + ' / ' + Iza.fmt.html(r.get('serie')) } },
          { text: 'Fornecedor', dataIndex: 'fornecedor', flex: 1, minWidth: 220, renderer: function (v, _m, r) { return Iza.fmt.html(v) + ' <span style="color:#888">' + Iza.fmt.cpfCnpj(r.get('fornecedorCnpj')) + '</span>' } },
          { text: 'Itens', dataIndex: 'itens', width: 60, align: 'right' },
          { text: 'Sem vínculo', dataIndex: 'semVinculo', width: 95, align: 'right', renderer: function (v) { return v ? '<span style="color:#b26a00">' + v + '</span>' : '<span style="color:#999">—</span>' } },
          { text: 'Total', dataIndex: 'total', width: 110, align: 'right', renderer: function (v) { return '<b>' + Iza.fmt.real(v) + '</b>' } },
          { text: 'Situação', dataIndex: 'situacao', width: 105, renderer: etiqueta },
        ],
        listeners: { itemdblclick: function (_g, r) { conferir(r.get('id'), carregar) } },
        bbar: ['->', { xtype: 'tbtext', itemId: 'total', text: '' }],
      }],
    })
    aberta = janela
    carregar()
    return janela
  }

  // a conferência: os itens da nota com a mercadoria e o vínculo; Concluir soma no estoque (só na importada)
  function conferir(id, depois) {
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'quantidade', 'preco', 'total', 'mercadoria'] })
    var nota = null
    var janela = Ext.create('Ext.window.Window', {
      title: 'Conferir a nota', iconCls: 'iza-ico-janela', modal: true, constrain: true, layout: 'border',
      width: Math.min(1050, Ext.getBody().getViewSize().width - 30), height: Math.min(560, Ext.getBody().getViewSize().height - 60),
      items: [
        { region: 'north', xtype: 'component', itemId: 'cabecalho', padding: '10 12', style: 'background:#f3f6fa;border-bottom:1px solid #d5dde8' },
        {
          region: 'center', xtype: 'grid', store: store, columnLines: true,
          tbar: [
            { text: 'Vincular a um produto', iconCls: 'iza-ico-alterar', handler: function () { comItem(function (m) { Iza.mercadorias.vincular(m, carregar) }) } },
            { text: 'Criar o produto', iconCls: 'iza-ico-novo', handler: function () { comItem(function (m) { Iza.mercadorias.criarProduto(m, carregar) }) } },
            '->', { xtype: 'tbtext', html: '<span class="iza-dica">O vínculo é da mercadoria: vale para as próximas notas deste fornecedor</span>' },
          ],
          columns: [
            { text: 'Código', width: 85, renderer: function (_v, _m, r) { return Iza.fmt.html(r.get('mercadoria').codigo) } },
            { text: 'Mercadoria', flex: 1, minWidth: 230, renderer: function (_v, _m, r) { return Iza.fmt.html(r.get('mercadoria').nome) } },
            { text: 'Un.', width: 50, renderer: function (_v, _m, r) { return Iza.fmt.html(r.get('mercadoria').unidade) } },
            { text: 'Qtd.', dataIndex: 'quantidade', width: 75, align: 'right', renderer: function (v) { return '<b>' + qtd(v) + '</b>' } },
            { text: 'Valor unit.', dataIndex: 'preco', width: 95, align: 'right', renderer: Iza.fmt.real },
            { text: 'Total', dataIndex: 'total', width: 95, align: 'right', renderer: Iza.fmt.real },
            { text: 'Produto (venda)', width: 300, renderer: function (_v, _m, r) { return Iza.mercadorias.vinculoHtml(r.get('mercadoria').vinculo) } },
          ],
          listeners: { itemdblclick: function (_g, r) { Iza.mercadorias.vincular(r.get('mercadoria'), carregar) } },
        },
      ],
      buttons: [
        { text: 'Concluir (atualiza o estoque)', itemId: 'concluir', iconCls: 'iza-ico-gravar', handler: function () { concluir() } },
        { text: 'Fechar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
      listeners: { destroy: function () { if (depois) depois() } },
    })
    function comItem(acao) {
      var r = janela.down('grid').getSelection()[0]
      if (!r)
        return Ext.Msg.alert('Atenção', 'Selecione um item.')
      acao(r.get('mercadoria'))
    }
    function carregar() {
      janela.setLoading('Carregando...')
      Iza.api.get('/aquisicoes/' + id).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar a nota.')
        nota = resposta.body.nota
        store.loadData(resposta.body.itens || [])
        janela.setTitle('Conferir a nota nº ' + nota.numero + ' / ' + nota.serie)
        janela.down('#cabecalho').setHtml('<b style="font-size:14px">' + Iza.fmt.html(nota.fornecedor) + '</b> <span style="color:#777">' + Iza.fmt.cpfCnpj(nota.fornecedorCnpj) + '</span>'
          + ' &nbsp; ' + etiqueta(nota.situacao)
          + '<br>Emissão ' + Iza.fmt.data(nota.emissao) + ' · ' + nota.itens + ' item(ns) · total <b>' + Iza.fmt.real(nota.total) + '</b>'
          + (nota.semVinculo ? ' · <span style="color:#b26a00">' + nota.semVinculo + ' sem vínculo com produto</span>' : '')
          + '<br><span style="color:#888">Chave ' + nota.chave.replace(/(\d{4})(?=\d)/g, '$1 ') + '</span>')
        janela.down('#concluir').setDisabled(nota.situacao === 'C')
      })
    }
    function concluir() {
      var aviso = nota.semVinculo ? '<br><br>' + nota.semVinculo + ' mercadoria(s) ainda sem vínculo com produto: o estoque delas sobe assim mesmo, e o vínculo pode ser feito depois.' : ''
      Ext.Msg.confirm('Concluir a conferência', 'Confirma que os itens da nota nº ' + nota.numero + ' chegaram? As quantidades entram no estoque das mercadorias.' + aviso, function (b) {
        if (b !== 'yes')
          return
        janela.setLoading('Concluindo...')
        Iza.api.post('/aquisicoes/' + id + '/conclusao', {}).then(function (resposta) {
          janela.setLoading(false)
          if (!resposta.success)
            return Iza.api.falha(resposta, 'Erro ao concluir.')
          Ext.toast('Nota concluída: estoque atualizado', null, 'br')
          carregar()
        })
      })
    }
    janela.show()
    carregar()
  }

  Iza.desktop.registrar('compras', abrir)
  return { abrir: abrir }
})()
