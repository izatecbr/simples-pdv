// Grupos de Produtos (Simples PDV): grupos e subgrupos (o subgrupo "pertence a" um grupo). Inativo: some da escolha
// no cadastro; com produtos ou subgrupos, não exclui (inative)
window.Iza = window.Iza || {}

Iza.grupos = (function () {
  var aberta = null

  // todos os grupos (para os combos do produto e o "pertence a")
  function todos() {
    return Iza.api.get('/grupos', { size: 500, sort: 'nome' }).then(function (r) { return r.success ? (r.body || []) : [] })
  }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'nome', 'inativo', 'subgrupo', 'pai', 'paiNome'] })
    function carregar() {
      janela.setLoading('Carregando...')
      todos().then(function (lista) {
        janela.setLoading(false)
        var nomes = {}
        lista.forEach(function (g) { nomes[g.id] = g.nome })
        // grupo e logo abaixo os subgrupos dele
        var grupos = lista.filter(function (g) { return !g.pai })
        var ordenada = []
        grupos.forEach(function (g) {
          ordenada.push(g)
          lista.filter(function (s) { return s.pai === g.id }).forEach(function (s) { ordenada.push(Ext.apply({ paiNome: nomes[s.pai] }, s)) })
        })
        store.loadData(ordenada)
        janela.down('#total').setText(grupos.length + ' grupo(s), ' + (lista.length - grupos.length) + ' subgrupo(s)')
      })
    }
    var selecionado = function () { return janela.down('grid').getSelection()[0] }

    var janela = Iza.desktop.janela({
      title: 'Grupos de Produtos',
      iconCls: 'iza-ico-janela',
      width: 700,
      height: 480,
      layout: 'fit',
      items: [{
        xtype: 'grid', store: store, columnLines: true,
        tbar: [
          { text: 'Novo', iconCls: 'iza-ico-novo', handler: function () { formulario(null, carregar) } },
          {
            text: 'Alterar', iconCls: 'iza-ico-alterar', handler: function () {
              var r = selecionado()
              if (!r)
                return Ext.Msg.alert('Atenção', 'Selecione um grupo na lista.')
              formulario(r.getData(), carregar)
            },
          },
          {
            text: 'Excluir', handler: function () {
              var r = selecionado()
              if (!r)
                return Ext.Msg.alert('Atenção', 'Selecione um grupo na lista.')
              Ext.Msg.confirm('Excluir', 'Excluir "' + Iza.fmt.html(r.get('nome')) + '"? Com produtos ou subgrupos não exclui: inative.', function (b) {
                if (b !== 'yes')
                  return
                Iza.api.excluir('/grupos/' + r.get('id')).then(function (resposta) {
                  if (!resposta.success)
                    return Iza.api.falha(resposta, 'Erro ao excluir.')
                  Ext.toast('Grupo excluído', null, 'br')
                  carregar()
                })
              })
            },
          },
          '->', { text: 'Atualizar', iconCls: 'iza-ico-buscar', handler: carregar },
        ],
        columns: [
          { text: 'ID', dataIndex: 'id', width: 60, align: 'right' },
          {
            text: 'Nome', dataIndex: 'nome', flex: 1,
            renderer: function (v, _m, r) {
              var nome = Iza.fmt.html(v)
              if (r.get('inativo'))
                nome = '<span style="color:#999;text-decoration:line-through">' + nome + '</span>'
              return r.get('pai') ? '<span style="color:#999">' + Iza.fmt.html(r.get('paiNome')) + ' ›</span> ' + nome : '<b>' + nome + '</b>'
            },
          },
          { text: 'Tipo', dataIndex: 'pai', width: 100, renderer: function (p) { return p ? 'subgrupo' : 'grupo' } },
          { text: 'Inativo', dataIndex: 'inativo', width: 70, renderer: function (v) { return v ? 'sim' : '' } },
        ],
        listeners: { itemdblclick: function (_g, r) { formulario(r.getData(), carregar) } },
        bbar: ['->', { xtype: 'tbtext', itemId: 'total', text: '' }],
      }],
    })
    aberta = janela
    carregar()
    return janela
  }

  function formulario(grupo, depois) {
    var g = grupo || {}
    var janela = Ext.create('Ext.window.Window', {
      title: grupo ? 'Alterar grupo #' + g.id : 'Novo grupo',
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 440,
      bodyPadding: 12,
      layout: 'anchor',
      defaults: { anchor: '100%', labelWidth: 90 },
      items: [
        { xtype: 'textfield', itemId: 'nome', fieldLabel: 'Nome *', value: g.nome || '', maxLength: 50, enforceMaxLength: true },
        {
          xtype: 'combo', itemId: 'pai', fieldLabel: 'Pertence a', editable: false, queryMode: 'local', displayField: 'nome',
          valueField: 'id', value: g.pai || 0, store: { fields: ['id', 'nome'], data: [{ id: 0, nome: 'Nenhum: é um grupo' }] },
        },
        { xtype: 'checkbox', itemId: 'inativo', boxLabel: 'Inativo (some da escolha no cadastro de produtos)', checked: !!g.inativo, hidden: !grupo },
      ],
      buttons: [
        { text: 'Gravar', iconCls: 'iza-ico-gravar', handler: gravar },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })
    janela.show()
    janela.down('#nome').focus(false, 100)
    // os grupos que podem ser pai: os que não são subgrupo, nunca ele mesmo
    todos().then(function (lista) {
      var pais = lista.filter(function (x) { return !x.pai && x.id !== g.id && (!x.inativo || x.id === g.pai) })
      janela.down('#pai').getStore().loadData([{ id: 0, nome: 'Nenhum: é um grupo' }].concat(pais.map(function (x) { return { id: x.id, nome: 'Subgrupo de ' + x.nome } })))
      janela.down('#pai').setValue(g.pai || 0)
    })

    function gravar() {
      var nome = janela.down('#nome').getValue().trim()
      if (!nome)
        return Ext.Msg.alert('Atenção', 'Informe o nome.')
      var pai = janela.down('#pai').getValue()
      var requisicao = { nome: nome, inativo: janela.down('#inativo').getValue(), pai: pai ? pai : null }
      janela.setLoading('Gravando...')
      var chamada = grupo ? Iza.api.put('/grupos/' + grupo.id, requisicao) : Iza.api.post('/grupos', requisicao)
      chamada.then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao gravar o grupo.')
        Ext.toast(grupo ? 'Grupo atualizado' : 'Grupo incluído', null, 'br')
        janela.destroy()
        depois && depois()
      })
    }
  }

  Iza.desktop.registrar('grupos', abrir)
  return { abrir: abrir, todos: todos }
})()
