// Aquisição › Notas de compra (núcleo novo): importar a nota pela chave de acesso (digitada ou bipada do DANFE) ou pelo
// arquivo XML, conferir e concluir. A SEFAZ é com o serviço de notas (izapay-nfe): aqui a nota já chega pronta.
//   Importada (I): o fornecedor e as mercadorias foram encontrados ou criados; o saldo ainda não mexe.
//   Concluída (C): o conferente bateu a nota com o que chegou e concluiu: o saldo das mercadorias subiu e o custo
//   passou a ser o da nota.
// São dois modais, um para cada tarefa: Conferir (o que chegou: quantidade e valor, e o Concluir) e Vínculos (qual produto
// da loja é cada mercadoria), que pode ser depois.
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
  // o que a importação deixou para uma pessoa ver
  var revisar = function (nota) {
    return (nota.novos ? ' · ' + nota.novos + ' produto(s) novo(s) para revisar em Produtos' : '') + (nota.semVinculo ? ' · ' + nota.semVinculo + ' item(ns) sem vínculo' : '')
  }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'chave', 'numero', 'serie', 'emissao', 'fornecedor', 'fornecedorCnpj', 'total', 'itens', 'semVinculo', 'situacao'] })
    var comNota = function (acao) {
      return function () {
        var r = janela.down('grid').getSelection()[0]
        if (!r)
          return Ext.Msg.alert('Atenção', 'Selecione uma nota na lista.')
        acao(r.get('id'), carregar)
      }
    }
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

    // pela chave: digitada, colada ou bipada (o leitor manda o Enter). Importada, abre direto a conferência
    function porChave() {
      var w = Ext.create('Ext.window.Window', {
        title: 'Buscar a nota pela chave', iconCls: 'iza-ico-janela', modal: true, constrain: true, width: 540, bodyPadding: 14, layout: 'anchor',
        items: [
          {
            xtype: 'textfield', itemId: 'chave', fieldLabel: 'Chave de acesso', labelAlign: 'top', anchor: '100%', maxLength: 60, enforceMaxLength: true,
            emptyText: 'os 44 números do DANFE', fieldStyle: 'font-size:15px', inputAttrTpl: 'inputmode="numeric" autocomplete="off"',
            listeners: {
              change: function (_c, v) { contar(v) },
              specialkey: function (_c, e) { if (e.getKey() === e.ENTER) buscar() },
            },
          },
          { xtype: 'component', itemId: 'conta', cls: 'iza-dica', html: 'Digite, cole ou passe o leitor no código de barras do DANFE.' },
        ],
        buttons: [
          { text: 'Buscar', iconCls: 'iza-ico-buscar', handler: function () { buscar() } },
          { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { w.destroy() } },
        ],
      })
      function contar(v) {
        var n = Iza.fmt.digitos(v || '').length
        w.down('#conta').setHtml(n === 44 ? '<b style="color:#2a7d3b">44 números: pronta para buscar</b>' : n + ' de 44 números')
      }
      function buscar() {
        var chave = Iza.fmt.digitos(w.down('#chave').getValue() || '')
        if (chave.length !== 44)
          return Ext.Msg.alert('Atenção', 'A chave tem 44 números (foram ' + chave.length + ').', function () { w.down('#chave').focus() })
        w.setLoading('Buscando na SEFAZ... pode levar um minuto')
        Iza.api.post('/aquisicoes', { chave: chave }).then(function (resposta) {
          if (!w.destroyed) w.setLoading(false)
          if (!resposta.success)
            return Iza.api.falha(resposta, 'Erro ao buscar a nota.')
          if (!w.destroyed) w.destroy()
          Ext.toast('Nota nº ' + resposta.body.numero + ' importada' + revisar(resposta.body), null, 'br')
          conferir(resposta.body.id, carregar)
        })
      }
      w.show()
      w.down('#chave').focus(false, 100)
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
              resultados.push('<b>' + Iza.fmt.html(arquivo.name) + '</b>: ' + Iza.fmt.html(resposta.success ? resposta.status.message + revisar(resposta.body) : (resposta.status && resposta.status.message) || 'erro'))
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
        emptyText: '<div style="padding:16px;color:#888">Nenhuma nota. Use "Buscar pela chave" para trazer a primeira.</div>',
        tbar: [
          { text: 'Buscar pela chave', iconCls: 'iza-ico-buscar', tooltip: 'Traz a nota da SEFAZ pela chave de acesso (44 números do DANFE)', handler: porChave },
          { text: 'Importar XML', iconCls: 'iza-ico-novo', tooltip: 'Um ou vários arquivos XML de NF-e', handler: importar },
          '-',
          { text: 'Conferir', iconCls: 'iza-ico-detalhar', tooltip: 'Bate a nota com o que chegou e atualiza o estoque', handler: comNota(conferir) },
          { text: 'Vínculos', iconCls: 'iza-ico-alterar', tooltip: 'Liga as mercadorias desta nota aos produtos da loja', handler: comNota(vinculos) },
          { text: 'Lotes', iconCls: 'iza-ico-alterar', tooltip: 'O lote e a validade dos itens desta nota', handler: comNota(lotes) },
          '->',
          { text: 'Atualizar', iconCls: 'iza-ico-buscar', handler: carregar },
        ],
        columns: [
          { text: 'Emissão', dataIndex: 'emissao', width: 95, renderer: Iza.fmt.data },
          { text: 'Nº / Série', dataIndex: 'numero', width: 95, renderer: function (v, _m, r) { return v + ' / ' + Iza.fmt.html(r.get('serie')) } },
          { text: 'Fornecedor', dataIndex: 'fornecedor', flex: 1, minWidth: 220, renderer: function (v, _m, r) { return Iza.fmt.html(v) + ' <span style="color:#888">' + Iza.fmt.cpfCnpj(r.get('fornecedorCnpj')) + '</span>' } },
          { text: 'Itens', dataIndex: 'itens', width: 60, align: 'right' },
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

  // o modal dos dois: o cabeçalho da nota e a grade. Cabe em monitor pequeno (1024 x 768)
  function modal(titulo, colunas, extra) {
    var tela = Ext.getBody().getViewSize()
    return Ext.create('Ext.window.Window', Ext.apply({
      title: titulo, iconCls: 'iza-ico-janela', modal: true, constrain: true, layout: 'border',
      width: Math.min(700, tela.width - 20), height: Math.min(400, tela.height - 50),
      items: [
        { region: 'north', xtype: 'component', itemId: 'cabecalho', padding: '6 10', style: 'background:#f3f6fa;border-bottom:1px solid #d5dde8' },
        Ext.apply({ region: 'center', xtype: 'grid', columnLines: true, columns: colunas }, extra.grade),
      ],
    }, extra.janela))
  }

  // valores = o total e a situação (só a conferência)
  function cabecalho(janela, nota, valores) {
    janela.down('#cabecalho').setHtml('<b>' + Iza.fmt.html(nota.fornecedor) + '</b> · nº ' + nota.numero + ' / ' + Iza.fmt.html(nota.serie)
      + ' · ' + Iza.fmt.data(nota.emissao)
      + (valores ? ' · <b>R$ ' + Iza.fmt.real(nota.total) + '</b> &nbsp; ' + etiqueta(nota.situacao) : ''))
  }

  // a conferência: a quantidade e o valor de cada item; Concluir soma no estoque (só na importada)
  function conferir(id, depois) {
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'quantidade', 'preco', 'total', 'mercadoria'] })
    var nota = null
    var janela = modal('Conferir a nota', [
      { text: 'Código', width: 80, renderer: function (_v, _m, r) { return Iza.fmt.html(r.get('mercadoria').codigo) } },
      { text: 'Mercadoria', flex: 1, minWidth: 180, renderer: function (_v, _m, r) { return Iza.fmt.html(r.get('mercadoria').nome) } },
      { text: 'Qtd.', dataIndex: 'quantidade', width: 65, align: 'right', renderer: function (v) { return '<b>' + qtd(v) + '</b>' } },
      { text: 'Un.', width: 45, renderer: function (_v, _m, r) { return Iza.fmt.html(r.get('mercadoria').unidade) } },
      { text: 'Valor unit.', dataIndex: 'preco', width: 85, align: 'right', renderer: Iza.fmt.real },
      { text: 'Total', dataIndex: 'total', width: 85, align: 'right', renderer: Iza.fmt.real },
    ], {
      grade: { store: store },
      janela: {
        buttons: [
          { text: 'Concluir (atualiza o estoque)', itemId: 'concluir', iconCls: 'iza-ico-gravar', disabled: true, handler: function () { concluir() } },
          { text: 'Fechar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
        ],
        listeners: { destroy: function () { if (depois) depois() } },
      },
    })
    function carregar() {
      janela.setLoading('Carregando...')
      Iza.api.get('/aquisicoes/' + id).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar a nota.')
        nota = resposta.body.nota
        store.loadData(resposta.body.itens || [])
        cabecalho(janela, nota, true)
        janela.down('#concluir').setDisabled(nota.situacao === 'C')
      })
    }
    function concluir() {
      Ext.Msg.confirm('Concluir a conferência', 'Os itens da nota nº ' + nota.numero + ' chegaram? As quantidades entram no estoque.', function (b) {
        if (b !== 'yes')
          return
        janela.setLoading('Concluindo...')
        Iza.api.post('/aquisicoes/' + id + '/conclusao', {}).then(function (resposta) {
          if (janela.destroyed) return
          janela.setLoading(false)
          if (!resposta.success)
            return Iza.api.falha(resposta, 'Erro ao concluir.')
          Ext.toast('Nota concluída: estoque atualizado', null, 'br')
          janela.destroy()
        })
      })
    }
    janela.show()
    carregar()
  }

  // os vínculos das mercadorias da nota: qual produto da loja é cada uma (a mercadoria repetida na nota aparece uma vez).
  // a importação já vincula; aqui ficam as que faltaram. Vincular todos: tenta de novo, e as que não deram mostram o motivo
  function vinculos(id, depois) {
    var motivos = {}
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'codigo', 'nome', 'unidade', 'eanUnidade', 'vinculo'] })
    var janela = modal('Vínculos das mercadorias da nota', [
      { text: 'Mercadoria', dataIndex: 'nome', flex: 1, minWidth: 180, renderer: Iza.fmt.html },
      { text: 'Un.', dataIndex: 'unidade', width: 45, renderer: Iza.fmt.html },
      { text: 'Cód. barras', dataIndex: 'eanUnidade', width: 115 },
      { text: 'Produto da loja', dataIndex: 'vinculo', flex: 1, minWidth: 180,
        renderer: function (v, meta, r) {
          var motivo = v && v.sugerido && motivos[r.get('id')]
          if (!motivo) return Iza.mercadorias.vinculoHtml(v)
          meta.tdAttr = 'data-qtip="' + Iza.fmt.html(motivo) + '"'
          return '<span style="color:#c0392b">✗ ' + Iza.fmt.html(motivo) + '</span>'
        },
      },
    ], {
      grade: { store: store, listeners: { itemdblclick: function (_g, r) { Iza.mercadorias.vincular(r.getData(), carregar) } } },
      janela: {
        buttons: [
          { xtype: 'tbtext', itemId: 'resultado', text: '' },
          '->',
          { text: 'Vincular todos', itemId: 'todos', iconCls: 'iza-ico-gravar', disabled: true, tooltip: 'Liga ao produto com o mesmo código de barras ou cria o que não existe', handler: function () { todos() } },
          {
            text: 'Vincular', iconCls: 'iza-ico-alterar', handler: function () {
              var r = janela.down('grid').getSelection()[0]
              if (!r)
                return Ext.Msg.alert('Atenção', 'Selecione uma mercadoria.')
              Iza.mercadorias.vincular(r.getData(), carregar)
            },
          },
          { text: 'Fechar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
        ],
        listeners: { destroy: function () { if (depois) depois() } },
      },
    })
    function carregar() {
      janela.setLoading('Carregando...')
      Iza.api.get('/aquisicoes/' + id).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar a nota.')
        var vistas = {}
        store.loadData((resposta.body.itens || []).map(function (i) { return i.mercadoria }).filter(function (m) {
          var nova = !vistas[m.id]
          vistas[m.id] = true
          return nova
        }))
        cabecalho(janela, resposta.body.nota)
        var sem = store.getRange().filter(function (r) { return r.get('vinculo').sugerido }).length
        janela.down('#todos').setDisabled(!sem)
        janela.down('#resultado').setText(sem ? '<b style="color:#b26a00">' + sem + '</b> de ' + store.getCount() + ' sem vínculo' : '<b style="color:#2a7d3b">Todas vinculadas</b>')
      })
    }
    function todos() {
      janela.setLoading('Vinculando...')
      Iza.api.post('/aquisicoes/' + id + '/vinculos', {}).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao vincular.')
        motivos = {}
        resposta.body.pendentes.forEach(function (p) { motivos[p.mercadoria] = p.motivo })
        Ext.toast(resposta.body.vinculadas ? resposta.body.vinculadas + ' mercadoria(s) vinculada(s)' + (resposta.body.novos ? ' · ' + resposta.body.novos + ' produto(s) novo(s) para revisar' : '') : 'Nenhuma pôde ser vinculada sozinha', null, 'br')
        carregar()
      })
    }
    janela.show()
    carregar()
  }

  // o lote e a validade de cada item, direto na grade (Tab passa para o próximo campo); antes ou depois de concluir
  function lotes(id, depois) {
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'nome', 'quantidade', 'unidade', 'numero', 'validade'] })
    var amarelo = function (meta) { meta.style = 'background:#fffbe6' }
    var janela = modal('Lotes da nota', [
      { text: 'Mercadoria', dataIndex: 'nome', flex: 1, minWidth: 180, renderer: Iza.fmt.html },
      { text: 'Qtd.', dataIndex: 'quantidade', width: 90, align: 'right', renderer: function (v, _m, r) { return qtd(v) + ' <span style="color:#777">' + Iza.fmt.html(r.get('unidade')) + '</span>' } },
      {
        text: 'Lote ✎', dataIndex: 'numero', width: 150, editor: { xtype: 'textfield', maxLength: 30, enforceMaxLength: true, selectOnFocus: true },
        renderer: function (v, meta) { amarelo(meta); return Iza.fmt.html(v) },
      },
      {
        text: 'Validade ✎', dataIndex: 'validade', width: 120, editor: { xtype: 'izadata', selectOnFocus: true },
        renderer: function (v, meta) { amarelo(meta); return Iza.fmt.validade(iso(v)) },
      },
    ], {
      grade: { store: store, sortableColumns: false, plugins: { ptype: 'cellediting', clicksToEdit: 1 }, viewConfig: { markDirty: false } },
      janela: {
        buttons: [
          { text: 'Gravar', iconCls: 'iza-ico-gravar', handler: function () { gravar() } },
          { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
        ],
      },
    })
    function iso(d) { return d ? Ext.Date.format(d, 'Y-m-d') : null }
    function gravar() {
      var itens = store.getModifiedRecords().map(function (r) { return { item: r.get('id'), numero: r.get('numero'), validade: iso(r.get('validade')) } })
      if (!itens.length)
        return janela.destroy()
      janela.setLoading('Gravando...')
      Iza.api.put('/aquisicoes/' + id + '/lotes', { itens: itens }).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao gravar os lotes.')
        janela.destroy()
        Ext.toast('Lotes gravados', null, 'br')
        if (depois) depois()
      })
    }
    janela.show()
    janela.setLoading('Carregando...')
    Iza.api.get('/aquisicoes/' + id).then(function (resposta) {
      if (janela.destroyed) return
      janela.setLoading(false)
      if (!resposta.success)
        return Iza.api.falha(resposta, 'Erro ao carregar a nota.')
      cabecalho(janela, resposta.body.nota)
      store.loadData(resposta.body.itens.map(function (i) {
        var l = i.lote || {}
        return { id: i.id, nome: i.mercadoria.nome, quantidade: i.quantidade, unidade: i.mercadoria.unidade, numero: l.numero || '', validade: l.validade ? Ext.Date.parse(l.validade, 'Y-m-d') : null }
      }))
    })
  }

  Iza.desktop.registrar('compras', abrir)
  return { abrir: abrir }
})()
