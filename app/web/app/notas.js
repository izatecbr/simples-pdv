// Notas de Entrada (Simples PDV): a NF-e de compra em etapas, cada setor na sua.
//   Importar: a chave do DANFE -> a SEFAZ devolve a nota (A1 da loja) -> a prévia (fornecedor, itens, duplicatas);
//             cada item já vinculado segue; o novo vira produto com o fiscal da nota (ou é ligado a um da loja)
//   F Conferência (estoque): conferiu os itens -> o estoque entra -> E Revisão
//   E Revisão (financeiro): as parcelas das duplicatas da nota (ajustáveis) -> C Concluída
window.Iza = window.Iza || {}

Iza.notas = (function () {
  var aberta = null
  var SITUACAO = {
    F: { texto: 'Conferência', cor: '#b26a00' },
    E: { texto: 'Revisão', cor: '#1d5fa8' },
    C: { texto: 'Concluída', cor: '#2a7d3b' },
    L: { texto: 'Cancelada', cor: '#888' },
  }
  var real = function (v) { return Ext.util.Format.number(v || 0, '0.000,00/i') }
  var quantidade = function (v) { return Ext.util.Format.number(v || 0, '0.000,###/i') }
  var chaveFormatada = function (c) { return String(c || '').replace(/(\d{4})(?=\d)/g, '$1 ') }

  // ─── a lista ───
  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var store = Ext.create('Ext.data.Store', {
      fields: ['id', 'localizador', 'numero', 'chave', 'fornecedor', 'dia', 'total', 'status', 'itens'],
    })
    var filtro = { F: ['F'], E: ['E'], A: ['F', 'E'], C: ['C'], L: ['L'] }

    function carregar() {
      var status = filtro[janela.down('#situacao').getValue()] || []
      janela.setLoading('Carregando...')
      Iza.api.get('/notas-entrada' + (status.length ? '?' + status.map(function (s) { return 'status=' + s }).join('&') : ''))
        .then(function (resposta) {
          janela.setLoading(false)
          if (!resposta.success && resposta.status.code !== 204)
            return Iza.api.falha(resposta, 'Erro ao carregar as notas.')
          store.loadData(resposta.body || [])
          // a lista recarregou: nada selecionado, os botões da nota voltam a ficar inativos
          habilitar(null)
          janela.down('#total').setText(store.getCount() + ' nota(s)')
        })
    }
    var selecionada = function () { return janela.down('grid').getSelection()[0] }
    function habilitar(registro) {
      var status = registro ? registro.get('status') : null
      janela.down('#conferir').setDisabled(status !== 'F')
      janela.down('#cancelar').setDisabled(status !== 'F')
      janela.down('#parcelas').setDisabled(status !== 'E')
      janela.down('#detalhar').setDisabled(!registro)
    }
    function exigir(status, acao) {
      var r = selecionada()
      if (!r)
        return Ext.Msg.alert('Atenção', 'Selecione uma nota na lista.')
      if (status && r.get('status') !== status)
        return Ext.Msg.alert('Atenção', 'Esta ação é para nota em ' + SITUACAO[status].texto + '.')
      acao(r.getData())
    }

    var janela = Iza.desktop.janela({
      title: 'Compras (notas de entrada)',
      iconCls: 'iza-ico-janela',
      width: 1000,
      height: 520,
      x: 24,
      y: 24,
      layout: 'fit',
      items: [{
        xtype: 'grid', store: store, columnLines: true,
        tbar: [
          { text: 'Importar NF-e', iconCls: 'iza-ico-novo', handler: function () { importar(carregar) } },
          '-',
          // habilitados pela nota selecionada: Conferir e Cancelar em F, Gerar Parcelas em E, Detalhar em qualquer uma
          { text: 'Conferir', itemId: 'conferir', disabled: true, iconCls: 'iza-ico-detalhar', tooltip: 'Estoque: os itens bateram com a nota (nota em Conferência)', handler: function () { exigir('F', function (n) { conferir(n, carregar) }) } },
          { text: 'Gerar Parcelas', itemId: 'parcelas', disabled: true, iconCls: 'iza-ico-gravar', tooltip: 'Financeiro: as parcelas da nota (nota em Revisão)', handler: function () { exigir('E', function (n) { parcelas(n, carregar) }) } },
          { text: 'Detalhar', itemId: 'detalhar', disabled: true, iconCls: 'iza-ico-detalhar', handler: function () { exigir(null, function (n) { detalhar(n) }) } },
          {
            text: 'Cancelar', iconCls: 'iza-ico-cancelar', itemId: 'cancelar', disabled: true, tooltip: 'Só em Conferência (o estoque ainda não entrou)', handler: function () {
              exigir('F', function (n) {
                Ext.Msg.confirm('Cancelar a importação', 'Cancelar a NF ' + Iza.fmt.html(n.numero) + '? O estoque ainda não entrou; a nota pode ser importada de novo.', function (botao) {
                  if (botao !== 'yes')
                    return
                  Iza.api.excluir('/notas-entrada/' + n.id).then(function (resposta) {
                    if (!resposta.success)
                      return Iza.api.falha(resposta, 'Erro ao cancelar.')
                    Ext.toast('Importação cancelada', null, 'br')
                    carregar()
                  })
                })
              })
            },
          },
          '->',
          {
            xtype: 'combo', itemId: 'situacao', fieldLabel: 'Situação', labelWidth: 60, width: 220, editable: false,
            queryMode: 'local', displayField: 'texto', valueField: 'id', value: 'A',
            store: { fields: ['id', 'texto'], data: [
              { id: 'A', texto: 'Em andamento' }, { id: 'F', texto: 'Conferência' }, { id: 'E', texto: 'Revisão' },
              { id: 'C', texto: 'Concluídas' }, { id: 'L', texto: 'Canceladas' }] },
            listeners: { change: carregar },
          },
          { text: 'Atualizar', iconCls: 'iza-ico-buscar', handler: carregar },
        ],
        columns: [
          { text: 'Nº NF', dataIndex: 'numero', width: 80, align: 'right' },
          { text: 'Fornecedor', dataIndex: 'fornecedor', flex: 2, minWidth: 200, renderer: Iza.fmt.html },
          { text: 'Data', dataIndex: 'dia', width: 90, renderer: Iza.fmt.data },
          { text: 'Itens', dataIndex: 'itens', width: 60, align: 'right' },
          { text: 'Total', dataIndex: 'total', width: 110, align: 'right', renderer: real },
          {
            text: 'Situação', dataIndex: 'status', width: 110,
            renderer: function (s) { var x = SITUACAO[s] || { texto: s, cor: '#333' }; return '<b style="color:' + x.cor + '">' + x.texto + '</b>' },
          },
          { text: 'Chave de acesso', dataIndex: 'chave', flex: 2, minWidth: 260, renderer: function (c) { return '<span style="font-family:monospace">' + chaveFormatada(c) + '</span>' } },
        ],
        listeners: {
          itemdblclick: function (_g, r) { detalhar(r.getData()) },
          // cada botão só fica ativo quando a nota selecionada está na situação dele
          selectionchange: function (_m, selecao) { habilitar(selecao[0]) },
        },
        bbar: ['->', { xtype: 'tbtext', itemId: 'total', text: '' }],
      }],
    })
    aberta = janela
    carregar()
    return janela
  }

  // ─── importar: consulta na SEFAZ, a prévia e a conclusão (F conferência) ───
  function importar(depois) {
    var previa = null
    var itens = Ext.create('Ext.data.Store', {
      fields: ['indice', 'codigo', 'descricao', 'ean', 'unidade', 'quantidade', 'valorUnitario', 'valorTotal', 'ncm',
        'cest', 'cfop', 'cclasstrib', 'classificacaoCadastrada', 'produto', 'produtoNome', 'preco'],
    })
    // os produtos da loja, para ligar um item da nota a um que já existe
    var produtos = Ext.create('Ext.data.Store', {
      fields: ['id', 'nome', 'sku'],
      proxy: {
        type: 'ajax', url: Iza.api.BASE + '/produtos', noCache: false, pageParam: '', startParam: '', limitParam: 'size',
        extraParams: { tipo: 'P' },
        reader: { type: 'json', rootProperty: 'body' },
      },
      pageSize: 20,
      listeners: { beforeload: function (s) { s.getProxy().setHeaders(Iza.api.cabecalhos()) } },
    })

    var janela = Ext.create('Ext.window.Window', {
      title: 'Importar NF-e de compra',
      iconCls: 'iza-ico-janela',
      modal: true,
      maximizable: true,
      width: 1100,
      height: 600,
      layout: 'border',
      items: [
        {
          region: 'north', xtype: 'form', bodyPadding: 10, border: false, cls: 'iza-filtro',
          items: [
            {
              xtype: 'fieldcontainer', layout: 'hbox',
              items: [
                {
                  xtype: 'textfield', itemId: 'chave', fieldLabel: 'Chave de acesso (DANFE)', labelWidth: 160, width: 600,
                  maxLength: 60, enforceMaxLength: true, emptyText: '44 dígitos: bipe o código de barras do DANFE ou digite',
                  enableKeyEvents: true, listeners: { specialkey: function (_c, e) { if (e.getKey() === e.ENTER) consultar() } },
                },
                { xtype: 'button', text: 'Consultar na SEFAZ', iconCls: 'iza-ico-buscar', margin: '0 0 0 8', handler: consultar },
              ],
            },
            { xtype: 'component', itemId: 'cabecalho', html: '<span class="iza-dica">Digite a chave e consulte: a nota vem da SEFAZ com o certificado da loja. Nada é gravado até "Importar".</span>' },
          ],
        },
        {
          region: 'center', xtype: 'grid', itemId: 'itens', store: itens, columnLines: true,
          plugins: { ptype: 'cellediting', clicksToEdit: 1 },
          columns: [
            { text: '#', dataIndex: 'indice', width: 40, align: 'right' },
            { text: 'Código', dataIndex: 'codigo', width: 90, renderer: Iza.fmt.html },
            { text: 'Descrição na nota', dataIndex: 'descricao', flex: 2, minWidth: 200, renderer: Iza.fmt.html },
            { text: 'Un', dataIndex: 'unidade', width: 50 },
            { text: 'Qtd', dataIndex: 'quantidade', width: 70, align: 'right', renderer: quantidade },
            { text: 'Vl Unit', dataIndex: 'valorUnitario', width: 85, align: 'right', renderer: real },
            { text: 'Total', dataIndex: 'valorTotal', width: 90, align: 'right', renderer: real },
            { text: 'NCM', dataIndex: 'ncm', width: 80 },
            {
              text: 'Produto da loja (clique para ligar)', dataIndex: 'produto', flex: 2, minWidth: 220,
              renderer: function (_v, meta, r) {
                if (r.get('produtoNome'))
                  return Iza.fmt.html(r.get('produtoNome'))
                meta.tdCls = 'iza-novo'
                return '<i>novo: cadastrar com os dados da nota</i>'
              },
              editor: {
                xtype: 'combo', store: produtos, displayField: 'nome', valueField: 'id', queryParam: 'localiza',
                minChars: 2, typeAhead: false, hideTrigger: false, forceSelection: true, emptyText: 'Nome ou SKU...',
              },
            },
            {
              text: 'Preço venda', dataIndex: 'preco', width: 95, align: 'right',
              renderer: function (v, meta, r) { return r.get('produtoNome') ? '<span style="color:#999">—</span>' : real(v) },
              editor: { xtype: 'numberfield', minValue: 0, decimalPrecision: 2, hideTrigger: true },
            },
            {
              text: 'IBS/CBS', dataIndex: 'cclasstrib', width: 75,
              renderer: function (v, meta, r) {
                if (v && !r.get('classificacaoCadastrada')) {
                  meta.tdAttr = 'data-qtip="Classificação ' + v + ' ainda não cadastrada: cadastre antes de vender com NFC-e"'
                  return '<span style="color:#b26a00">' + v + ' ⚠</span>'
                }
                return v || ''
              },
            },
          ],
          listeners: {
            // o preço só vale para o produto novo; ligar um da loja traz o nome dele
            beforeedit: function (_e, ctx) { return !(ctx.field === 'preco' && ctx.record.get('produtoNome')) },
            edit: function (editor, ctx) {
              if (ctx.field !== 'produto')
                return
              var escolhido = produtos.getById(ctx.value)
              ctx.record.set('produtoNome', escolhido ? escolhido.get('nome') : null)
              if (!escolhido)
                ctx.record.set('produto', null)
            },
          },
        },
        { region: 'south', xtype: 'component', itemId: 'duplicatas', padding: '6 10', cls: 'iza-dica', html: '' },
      ],
      buttons: [
        { text: 'Importar (vai para conferência)', itemId: 'importar', iconCls: 'iza-ico-gravar', disabled: true, handler: concluir },
        { text: 'Fechar', handler: function () { janela.destroy() } },
      ],
    })
    janela.show()
    janela.down('#chave').focus(false, 100)

    function consultar() {
      var chave = Iza.fmt.digitos(janela.down('#chave').getValue())
      if (chave.length !== 44)
        return Ext.Msg.alert('Atenção', 'A chave de acesso tem 44 dígitos.')
      janela.setLoading('Consultando a SEFAZ...')
      Iza.api.get('/notas-entrada/consulta/' + chave).then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'A nota não foi encontrada.')
        previa = resposta.body
        var f = previa.fornecedor || {}
        janela.down('#cabecalho').setHtml(
          '<b>NF ' + Iza.fmt.html(previa.numero) + ' série ' + Iza.fmt.html(previa.serie) + '</b> de ' + Iza.fmt.data(previa.emissao)
          + ' · <b>' + Iza.fmt.html(f.nome) + '</b> (' + Iza.fmt.cpfCnpj(f.cnpj) + ') '
          + (f.id ? '<span style="color:#2a7d3b">fornecedor cadastrado</span>' : '<span style="color:#b26a00">fornecedor novo: será cadastrado</span>')
          + ' · Produtos R$ ' + real(previa.valorProdutos) + ' · <b>Total R$ ' + real(previa.valorNota) + '</b>'
          + (previa.importada ? ' · <b style="color:#c0392b">JÁ IMPORTADA</b>' : ''))
        itens.loadData((previa.itens || []).map(function (i) { return Ext.apply({ preco: i.valorUnitario }, i) }))
        var dups = previa.duplicatas || []
        janela.down('#duplicatas').setHtml(dups.length
          ? 'Duplicatas: ' + dups.map(function (d) { return Iza.fmt.html(d.numero) + ' venc. ' + Iza.fmt.data(d.vencimento) + ' R$ ' + real(d.valor) }).join(' · ')
          : 'Sem duplicatas na nota (o financeiro define as parcelas).')
        janela.down('#importar').setDisabled(!!previa.importada)
      })
    }

    function concluir() {
      if (!previa)
        return
      var novos = itens.queryBy(function (r) { return !r.get('produtoNome') }).getCount()
      Ext.Msg.confirm('Importar a nota', 'Importar a NF ' + Iza.fmt.html(previa.numero) + '? '
        + (novos ? novos + ' produto(s) novo(s) serão cadastrados com os dados da nota. ' : '')
        + 'A compra vai para a CONFERÊNCIA do estoque.', function (botao) {
        if (botao !== 'yes')
          return
        var requisicao = {
          chave: previa.chave,
          itens: itens.getRange().map(function (r) {
            return { indice: r.get('indice'), produto: r.get('produto') || null, preco: r.get('produtoNome') ? null : r.get('preco') }
          }),
        }
        janela.setLoading('Importando...')
        Iza.api.post('/notas-entrada', requisicao).then(function (resposta) {
          janela.setLoading(false)
          if (!resposta.success)
            return Iza.api.falha(resposta, 'Erro ao importar a nota.')
          var b = resposta.body || {}
          Ext.toast('Nota importada: em conferência (' + (b.produtosCriados || 0) + ' produto(s) novo(s))', null, 'br')
          janela.destroy()
          depois && depois()
        })
      })
    }
  }

  // ─── a compra (detalhe): para conferir e para consultar ───
  function janelaDetalhe(nota, titulo, rodape, botoes) {
    var store = Ext.create('Ext.data.Store', {
      fields: ['produto', 'nome', 'unidade', 'quantidade', 'custo', 'total', 'codigoFornecedor', 'descricaoNota', 'unidadeNota'],
    })
    var janela = Ext.create('Ext.window.Window', {
      title: titulo,
      iconCls: 'iza-ico-janela',
      modal: true,
      maximizable: true,
      width: 980,
      height: 520,
      layout: 'border',
      items: [
        { region: 'north', xtype: 'component', itemId: 'cabecalho', padding: '8 10', html: '' },
        {
          region: 'center', xtype: 'grid', store: store, columnLines: true,
          columns: [
            { text: 'Produto da loja', dataIndex: 'nome', flex: 2, minWidth: 200, renderer: Iza.fmt.html },
            { text: 'Un', dataIndex: 'unidade', width: 50 },
            { text: 'Qtd', dataIndex: 'quantidade', width: 80, align: 'right', renderer: quantidade },
            { text: 'Custo', dataIndex: 'custo', width: 90, align: 'right', renderer: real },
            { text: 'Total', dataIndex: 'total', width: 100, align: 'right', renderer: real },
            { text: 'Cód. fornecedor', dataIndex: 'codigoFornecedor', width: 110, renderer: Iza.fmt.html },
            { text: 'Descrição na nota', dataIndex: 'descricaoNota', flex: 2, minWidth: 180, renderer: Iza.fmt.html },
            { text: 'Un nota', dataIndex: 'unidadeNota', width: 65 },
          ],
        },
        Ext.apply({ region: 'south' }, rodape || { xtype: 'component', height: 0 }),
      ],
      buttons: botoes(function () { return janela }),
    })
    janela.show()
    janela.setLoading('Carregando...')
    Iza.api.get('/notas-entrada/' + nota.id).then(function (resposta) {
      janela.setLoading(false)
      if (!resposta.success)
        return Iza.api.falha(resposta, 'Erro ao carregar a nota.')
      var d = resposta.body
      var s = SITUACAO[d.status] || { texto: d.status, cor: '#333' }
      janela.down('#cabecalho').setHtml('<b>NF ' + Iza.fmt.html(d.numero) + '</b> · ' + Iza.fmt.html(d.fornecedor) + ' · '
        + Iza.fmt.data(d.dia) + ' · <b style="color:' + s.cor + '">' + s.texto + '</b> · Total R$ <b>' + real(d.total) + '</b>'
        + '<br><span class="iza-dica">Chave ' + chaveFormatada(d.chave) + (d.detalhe ? ' · ' + Iza.fmt.html(d.detalhe) : '') + '</span>')
      store.loadData(d.itens || [])
    })
    return janela
  }

  function detalhar(nota) {
    janelaDetalhe(nota, 'Nota de entrada · NF ' + Iza.fmt.html(nota.numero), null, function (j) {
      return [{ text: 'Fechar', handler: function () { j().destroy() } }]
    })
  }

  // ─── conferir (estoque): os itens bateram -> o estoque entra -> E revisão ───
  function conferir(nota, depois) {
    janelaDetalhe(nota, 'Conferência · NF ' + Iza.fmt.html(nota.numero), {
      xtype: 'form', bodyPadding: 8, border: false,
      items: [{ xtype: 'textfield', itemId: 'observacao', anchor: '100%', fieldLabel: 'Observação', labelWidth: 80, emptyText: 'Opcional (ex.: conferido por João)' }],
    }, function (j) {
      return [
        {
          text: 'Itens conferidos: dar entrada no estoque', iconCls: 'iza-ico-gravar', handler: function () {
            var janela = j()
            janela.setLoading('Atualizando o estoque...')
            Iza.api.post('/notas-entrada/' + nota.id + '/conferencia', { observacao: janela.down('#observacao').getValue() })
              .then(function (resposta) {
                janela.setLoading(false)
                if (!resposta.success)
                  return Iza.api.falha(resposta, 'Erro na conferência.')
                Ext.toast('Conferida: estoque atualizado. A nota foi para a revisão do financeiro.', null, 'br')
                janela.destroy()
                depois && depois()
              })
          },
        },
        { text: 'Fechar', handler: function () { j().destroy() } },
      ]
    })
  }

  // ─── parcelas (financeiro): das duplicatas da nota, ajustáveis -> C concluída ───
  function parcelas(nota, depois) {
    var store = Ext.create('Ext.data.Store', { fields: ['numero', { name: 'vencimento', type: 'date', dateFormat: 'Y-m-d' }, 'valor'] })
    var somar = function () { return store.getRange().reduce(function (s, r) { return s + (Number(r.get('valor')) || 0) }, 0) }
    var janela = Ext.create('Ext.window.Window', {
      title: 'Parcelas · NF ' + Iza.fmt.html(nota.numero) + ' · ' + Iza.fmt.html(nota.fornecedor),
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 520,
      height: 380,
      layout: 'fit',
      items: [{
        xtype: 'grid', store: store, columnLines: true,
        plugins: { ptype: 'cellediting', clicksToEdit: 1 },
        tbar: [
          { text: 'Parcela', iconCls: 'iza-ico-novo', handler: function () { store.add({ numero: String(store.getCount() + 1), vencimento: new Date(), valor: 0 }) } },
          {
            text: 'Tirar', handler: function () {
              var r = janela.down('grid').getSelection()[0]
              if (r) store.remove(r)
            },
          },
          '->',
          { xtype: 'tbtext', itemId: 'soma', text: '' },
        ],
        columns: [
          { text: 'Nº', dataIndex: 'numero', width: 80, editor: { xtype: 'textfield' } },
          { text: 'Vencimento', dataIndex: 'vencimento', width: 130, xtype: 'datecolumn', format: 'd/m/Y', editor: { xtype: 'datefield', format: 'd/m/Y' } },
          { text: 'Valor', dataIndex: 'valor', flex: 1, align: 'right', renderer: real, editor: { xtype: 'numberfield', minValue: 0, decimalPrecision: 2, hideTrigger: true } },
        ],
      }],
      buttons: [
        { text: 'Gerar parcelas (concluir)', iconCls: 'iza-ico-gravar', handler: gerar },
        { text: 'Fechar', handler: function () { janela.destroy() } },
      ],
    })
    var atualizarSoma = function () {
      janela.down('#soma').setText('Soma R$ <b>' + real(somar()) + '</b> · Total da nota R$ <b>' + real(nota.total) + '</b>')
    }
    store.on('datachanged', atualizarSoma)
    store.on('update', atualizarSoma)
    janela.show()
    janela.setLoading('Lendo as duplicatas da nota...')
    Iza.api.get('/notas-entrada/' + nota.id + '/duplicatas').then(function (resposta) {
      janela.setLoading(false)
      if (!resposta.success)
        return Iza.api.falha(resposta, 'Erro ao ler as duplicatas.')
      store.loadData(resposta.body || [])
      atualizarSoma()
    })

    function gerar() {
      var lista = store.getRange().map(function (r) {
        return { numero: r.get('numero'), vencimento: r.get('vencimento') ? Ext.Date.format(r.get('vencimento'), 'Y-m-d') : null, valor: Number(r.get('valor')) || 0 }
      })
      if (!lista.length)
        return Ext.Msg.alert('Atenção', 'Informe ao menos uma parcela.')
      if (Math.abs(somar() - nota.total) > 0.009)
        return Ext.Msg.alert('Atenção', 'A soma das parcelas precisa ser igual ao total da nota (R$ ' + real(nota.total) + ').')
      janela.setLoading('Gerando as parcelas...')
      Iza.api.post('/notas-entrada/' + nota.id + '/parcelas', { parcelas: lista }).then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao gerar as parcelas.')
        Ext.toast('Parcelas geradas: estão em Pagamentos (a prazo). Nota concluída.', null, 'br')
        janela.destroy()
        depois && depois()
      })
    }
  }

  Iza.desktop.registrar('notas', abrir)
  return { abrir: abrir }
})()
