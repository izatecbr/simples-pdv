// Transferências (Simples PDV): as CONVERSÕES (origem -> destino x fator, ex.: 1 CX = 12 UN), cadastradas uma vez, e o
// TRANSFERIR ("abrir a caixa": a origem desce, o destino sobe quantidade x fator), com o histórico. A mesma lógica do
// izapay-web (Produto › Transferências). O saldo pode ficar negativo (a transferência não é barrada)
window.Iza = window.Iza || {}

Iza.transferencias = (function () {
  var aberta = null
  var sigla = function (u) { var x = Iza.unidade(u && u.id ? u.id : u); return x ? x.sigla : '' }
  var produto = function (p) { return p ? Iza.fmt.html(p.nome) + ' <span style="color:#888">(' + sigla(p.unidade) + ')</span>' : '' }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var conversoes = Ext.create('Ext.data.Store', { fields: ['id', 'origem', 'destino', 'fator', 'inativo'] })
    var historico = Iza.api.storePaginado('/produtos/conversoes/transferencias',
      ['id', 'origem', 'destino', 'quantidadeOrigem', 'quantidadeDestino', 'fator', 'observacao', 'data', 'loteRotulo'],
      function () { return { sort: 'id,desc' } }, 20)

    function carregar() {
      Iza.api.get('/produtos/conversoes').then(function (resposta) {
        if (!resposta.success && resposta.status.code !== 204)
          return Iza.api.falha(resposta, 'Erro ao carregar as conversões.')
        conversoes.loadData(resposta.body || [])
        habilitar(null)
      })
      historico.loadPage(1)
    }
    var selecionada = function () { return janela.down('#conversoes').getSelection()[0] }
    function habilitar(r) {
      var ativa = r && !r.get('inativo')
      janela.down('#transferir').setDisabled(!ativa)
      janela.down('#fator').setDisabled(!ativa)
      janela.down('#inativar').setDisabled(!ativa)
    }

    var janela = Iza.desktop.janela({
      title: 'Transferências',
      iconCls: 'iza-ico-janela',
      width: 980,
      height: 560,
      layout: { type: 'vbox', align: 'stretch' },
      items: [
        {
          xtype: 'grid', itemId: 'conversoes', title: 'Conversões (cadastradas uma vez)', flex: 1, store: conversoes, columnLines: true,
          tbar: [
            { text: 'Nova conversão', iconCls: 'iza-ico-novo', handler: function () { novaConversao(carregar) } },
            { text: 'Transferir', itemId: 'transferir', iconCls: 'iza-ico-gravar', disabled: true, handler: function () { transferir(selecionada().getData(), carregar) } },
            { text: 'Alterar fator', itemId: 'fator', iconCls: 'iza-ico-alterar', disabled: true, handler: function () { alterarFator(selecionada().getData(), carregar) } },
            {
              text: 'Inativar', itemId: 'inativar', disabled: true, handler: function () {
                var c = selecionada().getData()
                Ext.Msg.confirm('Inativar', 'Inativar a conversão ' + Iza.fmt.html(c.origem.nome) + ' → ' + Iza.fmt.html(c.destino.nome) + '? O histórico fica.', function (b) {
                  if (b !== 'yes')
                    return
                  Iza.api.excluir('/produtos/conversoes/' + c.id).then(function (resposta) {
                    if (!resposta.success)
                      return Iza.api.falha(resposta, 'Erro ao inativar.')
                    Ext.toast('Conversão inativada', null, 'br')
                    carregar()
                  })
                })
              },
            },
            '->', { text: 'Atualizar', iconCls: 'iza-ico-buscar', handler: carregar },
          ],
          columns: [
            { text: 'Origem (sai)', dataIndex: 'origem', flex: 2, renderer: produto },
            { text: '', width: 30, align: 'center', renderer: function () { return '→' } },
            { text: 'Destino (entra)', dataIndex: 'destino', flex: 2, renderer: produto },
            {
              text: 'Fator', dataIndex: 'fator', width: 170,
              renderer: function (f, _m, r) { return '1 ' + sigla(r.get('origem').unidade) + ' = <b>' + Iza.fmt.quantidade(f) + '</b> ' + sigla(r.get('destino').unidade) },
            },
            { text: 'Situação', dataIndex: 'inativo', width: 80, renderer: function (v) { return v ? '<span style="color:#999">inativa</span>' : 'ativa' } },
          ],
          listeners: {
            selectionchange: function (_m, s) { habilitar(s[0]) },
            itemdblclick: function (_g, r) { if (!r.get('inativo')) transferir(r.getData(), carregar) },
          },
        },
        {
          xtype: 'grid', title: 'Histórico de transferências', flex: 1, store: historico, columnLines: true,
          columns: [
            { text: 'Data', dataIndex: 'data', width: 130, renderer: function (d) { return d ? Iza.fmt.data(d.dia) + ' ' + String(d.hora || '').slice(0, 5) : '' } },
            { text: 'Origem', dataIndex: 'origem', flex: 2, renderer: produto },
            { text: 'Saiu', dataIndex: 'quantidadeOrigem', width: 80, align: 'right', renderer: Iza.fmt.quantidade },
            { text: 'Lote', dataIndex: 'loteRotulo', width: 100, renderer: function (v) { return v ? Iza.fmt.html(v) : '<span style="color:#999">sem lote</span>' } },
            { text: 'Destino', dataIndex: 'destino', flex: 2, renderer: produto },
            { text: 'Entrou', dataIndex: 'quantidadeDestino', width: 80, align: 'right', renderer: Iza.fmt.quantidade },
            { text: 'Observação', dataIndex: 'observacao', flex: 1, renderer: Iza.fmt.html },
          ],
          bbar: { xtype: 'pagingtoolbar', store: historico },
        },
      ],
    })
    aberta = janela
    carregar()
    return janela
  }

  // combo de produto (busca na API pelo nome ou SKU), com a unidade no nome
  function comboProduto(itemId, rotulo) {
    var store = Iza.api.storePaginado('/produtos', ['id', 'nome', 'unidade', 'estoque'], null, 20)
    return {
      xtype: 'combo', itemId: itemId, fieldLabel: rotulo, store: store, displayField: 'nome', valueField: 'id', queryParam: 'localiza',
      queryMode: 'remote', minChars: 2, forceSelection: true, emptyText: 'Nome ou SKU...', anchor: '100%',
      // a busca do combo vai no queryParam ("localiza"), junto da página
      tpl: Ext.create('Ext.XTemplate', '<ul class="x-list-plain"><tpl for="."><li role="option" class="x-boundlist-item">{nome:htmlEncode} <span style="color:#888">({[Iza.unidade(values.unidade) ? Iza.unidade(values.unidade).sigla : ""]})</span></li></tpl></ul>'),
    }
  }

  function novaConversao(depois) {
    var janela = Ext.create('Ext.window.Window', {
      title: 'Nova conversão',
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 520,
      bodyPadding: 12,
      layout: 'anchor',
      defaults: { labelWidth: 110 },
      items: [
        comboProduto('origem', 'Origem (sai)'),
        comboProduto('destino', 'Destino (entra)'),
        { xtype: 'numberfield', itemId: 'fator', fieldLabel: 'Fator', width: 240, minValue: 0.001, decimalPrecision: 3, hideTrigger: true },
        { xtype: 'component', cls: 'iza-dica', html: '1 unidade da origem = FATOR unidades do destino. Ex.: 1 CX (compra) = 12 UN (venda).' },
      ],
      buttons: [
        {
          text: 'Gravar', iconCls: 'iza-ico-gravar', handler: function () {
            var origem = janela.down('#origem').getValue()
            var destino = janela.down('#destino').getValue()
            var fator = janela.down('#fator').getValue()
            if (!origem || !destino || !fator)
              return Ext.Msg.alert('Atenção', 'Escolha a origem, o destino e o fator.')
            janela.setLoading('Gravando...')
            Iza.api.post('/produtos/conversoes', { origem: origem, destino: destino, fator: fator }).then(function (resposta) {
              janela.setLoading(false)
              if (!resposta.success)
                return Iza.api.falha(resposta, 'Erro ao gravar a conversão.')
              Ext.toast('Conversão incluída', null, 'br')
              janela.destroy()
              depois && depois()
            })
          },
        },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })
    janela.show()
  }

  function alterarFator(conversao, depois) {
    Ext.Msg.prompt('Alterar fator', '1 ' + Iza.fmt.html(conversao.origem.nome) + ' = quantas unidades de ' + Iza.fmt.html(conversao.destino.nome) + '?', function (b, texto) {
      if (b !== 'ok')
        return
      var fator = Number(String(texto).replace(',', '.'))
      if (!(fator > 0))
        return Ext.Msg.alert('Atenção', 'Informe um fator maior que zero.')
      Iza.api.put('/produtos/conversoes/' + conversao.id, { fator: fator }).then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao alterar o fator.')
        Ext.toast('Fator alterado', null, 'br')
        depois && depois()
      })
    }, null, false, String(conversao.fator))
  }

  // "abrir a caixa": a origem desce a quantidade; o destino sobe quantidade x fator. Se a origem tem lotes com saldo,
  // escolhe de qual saiu (já vem o de validade mais próxima; "Sem lote" também vale): o saldo dele baixa na hora
  function transferir(conversao, depois) {
    var lotes = Ext.create('Ext.data.Store', { fields: ['id', 'rotulo', 'texto', 'saldo'] })
    var janela = Ext.create('Ext.window.Window', {
      title: 'Transferir · ' + Iza.fmt.html(conversao.origem.nome) + ' → ' + Iza.fmt.html(conversao.destino.nome),
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 520,
      bodyPadding: 12,
      layout: 'anchor',
      defaults: { anchor: '100%', labelWidth: 120 },
      items: [
        {
          xtype: 'numberfield', itemId: 'quantidade', fieldLabel: 'Quantidade (' + sigla(conversao.origem.unidade) + ')', minValue: 0.001,
          decimalPrecision: 3, hideTrigger: true, value: 1,
          listeners: {
            change: function (c, v) {
              janela.down('#resultado').setHtml('Sai <b>' + Iza.fmt.quantidade(v) + ' ' + sigla(conversao.origem.unidade) + '</b> de ' + Iza.fmt.html(conversao.origem.nome)
                + ' e entra <b>' + Iza.fmt.quantidade((v || 0) * conversao.fator) + ' ' + sigla(conversao.destino.unidade) + '</b> em ' + Iza.fmt.html(conversao.destino.nome) + '.')
            },
          },
        },
        {
          xtype: 'combo', itemId: 'lote', fieldLabel: 'Lote', store: lotes, displayField: 'texto', valueField: 'id', queryMode: 'local',
          editable: false, hidden: true,
        },
        { xtype: 'textfield', itemId: 'observacao', fieldLabel: 'Observação', emptyText: 'Opcional' },
        { xtype: 'component', itemId: 'resultado', padding: '6 0 0 0', html: '' },
      ],
      buttons: [
        {
          text: 'Transferir', iconCls: 'iza-ico-gravar', handler: function () {
            var quantidade = janela.down('#quantidade').getValue()
            if (!(quantidade > 0))
              return Ext.Msg.alert('Atenção', 'Informe a quantidade.')
            var lote = janela.down('#lote').getValue() || null
            var escolhido = lote && lotes.getById(lote)
            if (escolhido && quantidade > escolhido.get('saldo'))
              return Ext.Msg.alert('Atenção', 'O lote ' + Iza.fmt.html(escolhido.get('rotulo')) + ' tem só ' + Iza.fmt.quantidade(escolhido.get('saldo'))
                + ' de saldo. Transfira até isso por ele, ou escolha "Sem lote".')
            janela.setLoading('Transferindo...')
            Iza.api.post('/produtos/conversoes/' + conversao.id + '/transferencias', { quantidade: quantidade, lote: lote, observacao: janela.down('#observacao').getValue().trim() || null })
              .then(function (resposta) {
                janela.setLoading(false)
                if (!resposta.success)
                  return Iza.api.falha(resposta, 'Erro ao transferir.')
                var r = resposta.body || {}
                Ext.toast('Transferido. Saldos: ' + Iza.fmt.quantidade(r.saldoOrigem) + ' ' + sigla(conversao.origem.unidade) + ' · '
                  + Iza.fmt.quantidade(r.saldoDestino) + ' ' + sigla(conversao.destino.unidade), null, 'br')
                janela.destroy()
                depois && depois()
              })
          },
        },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })
    janela.show()
    // os lotes da origem com saldo, da validade mais próxima (o primeiro já vem escolhido)
    Iza.api.get('/produtos/lotes').then(function (resposta) {
      var daOrigem = ((resposta.success && resposta.body) || []).filter(function (l) { return l.produto === conversao.origem.id })
      if (!daOrigem.length || janela.destroyed)
        return
      var u = sigla(conversao.origem.unidade)
      lotes.loadData([{ id: 0, rotulo: '', texto: 'Sem lote', saldo: 0 }].concat(daOrigem.map(function (l) {
        var rotulo = l.codigo ? l.id + '-' + l.codigo : String(l.id)
        return { id: l.id, rotulo: rotulo, saldo: l.saldo, texto: rotulo + ' · vence ' + Iza.fmt.data(l.validade) + ' · saldo ' + Iza.fmt.quantidade(l.saldo) + ' ' + u }
      })))
      var combo = janela.down('#lote')
      combo.setValue(daOrigem[0].id)
      combo.show()
    })
    janela.down('#quantidade').fireEvent('change', janela.down('#quantidade'), 1)
    janela.down('#quantidade').focus(true, 100)
  }

  Iza.desktop.registrar('transferencias', abrir)
  return { abrir: abrir }
})()
