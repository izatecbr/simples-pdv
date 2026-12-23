// Comercialização › Maquininha: as operações no PayGo (TEF), da mais recente. A venda normal passa pelo autoatendimento; aqui
// ficam a cobrança avulsa (sem venda), o cancelamento dela e o menu administrativo: é o que a homologação pede.
// Nº = a identificação da operação no PayGo (campo 001-000), a que vai na planilha de testes
window.Iza = window.Iza || {}

Iza.maquininha = (function () {
  var aberta = null
  var MEIOS = [['PIX', 'Pix'], ['DEBITO', 'Débito'], ['CREDITO', 'Crédito']]
  var TIPO = { CRT: 'Venda', CNC: 'Cancelamento', ADM: 'Administrativo' }
  var SITUACAO = {
    EN: ['#1d4f91', '#dfeaf9', 'Na maquininha'], AP: ['#8a5a00', '#fff0cf', 'Aprovada, falta decidir'], VD: ['#8a5a00', '#fff0cf', 'Confirmando'],
    DE: ['#8a5a00', '#fff0cf', 'Desfazendo'], CF: ['#1e6b33', '#dff3e4', 'Confirmada'], DF: ['#555', '#e8eaed', 'Desfeita'],
    NG: ['#a32020', '#fde0e0', 'Não aprovada'], CA: ['#555', '#e8eaed', 'Cancelada'],
  }
  var selo = function (s) {
    var x = SITUACAO[s] || ['#555', '#e8eaed', s]
    return '<span style="display:inline-block;padding:1px 8px;border-radius:9px;font-weight:bold;color:' + x[0] + ';background:' + x[1] + '">' + x[2] + '</span>'
  }
  var pagamento = function (o) {
    var m = Ext.Array.findBy(MEIOS, function (x) { return x[0] === o.meio })
    return (m ? m[1] : '') + (o.parcelas > 1 ? ' ' + o.parcelas + 'x' : '')
  }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      aberta.toFront()
      aberta.carregar()
      return aberta
    }
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'numero', 'tipo', 'status', 'meio', 'valor', 'parcelas', 'nsu', 'cartao', 'mensagem', 'data'] })
    var relogio

    function carregar() {
      clearTimeout(relogio)
      Iza.api.get('/tef').then(function (resposta) {
        if (janela.destroyed) return
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar as operações.')
        var p = resposta.body
        var grade = janela.down('grid')
        var antes = grade.getSelection()[0]
        store.loadData(p.operacoes)
        var agora = antes && store.findRecord('id', antes.get('id'), 0, false, false, true)
        if (agora)
          grade.setSelection(agora)
        janela.down('#situacao').setText(!p.ligado ? '<b style="color:#a32020">Desligada: o pagamento é simulado.</b> Para ligar, informe TEF_REGISTRO em dados\\tef.txt'
          : !p.instalado ? '<b style="color:#a32020">O PayGo não está instalado neste computador</b>' : '<b style="color:#1e6b33">Ligada</b>')
        ;['nova', 'administrativo'].forEach(function (b) { janela.down('#' + b).setDisabled(!p.ligado) })
        // enquanto houver algo andando, a lista se atualiza sozinha
        clearTimeout(relogio)
        if (p.ligado && p.operacoes.some(function (o) { return ['EN', 'VD', 'DE'].indexOf(o.status) >= 0 }))
          relogio = setTimeout(carregar, 1500)
      })
    }

    function pedir(caminho, dados, depois) {
      janela.setLoading('Enviando...')
      Iza.api.post(caminho, dados || {}).then(function (resposta) {
        if (janela.destroyed) return
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Não foi possível falar com a maquininha.')
        if (depois) depois()
        carregar()
      })
    }

    function selecionada() {
      var r = janela.down('grid').getSelection()[0]
      if (!r)
        Ext.Msg.alert('Atenção', 'Selecione uma operação na lista.')
      return r && r.data
    }

    function nova() {
      var modal = Ext.create('Ext.window.Window', {
        title: 'Cobrança avulsa', iconCls: 'iza-ico-janela', modal: true, width: 340, bodyPadding: 12, defaults: { anchor: '100%', labelWidth: 90 }, layout: 'anchor', defaultFocus: '#valor',
        items: [
          { xtype: 'izamoeda', itemId: 'valor', fieldLabel: 'Valor' },
          {
            xtype: 'combo', itemId: 'meio', fieldLabel: 'Pagamento', store: MEIOS, value: 'CREDITO', editable: false,
            listeners: { change: function (_c, v) { modal.down('#parcelas').setDisabled(v !== 'CREDITO').setValue(1) } },
          },
          { xtype: 'numberfield', itemId: 'parcelas', fieldLabel: 'Parcelas', value: 1, minValue: 1, maxValue: 99, allowDecimals: false },
          { xtype: 'textfield', itemId: 'rede', fieldLabel: 'Rede', emptyText: 'vazio: escolhe no PayGo', maxLength: 8, enforceMaxLength: true },
          { xtype: 'checkbox', itemId: 'segurar', boxLabel: 'Não confirmar sozinha (teste de queda de energia)' },
        ],
        buttons: [
          {
            text: 'Cobrar', iconCls: 'iza-ico-gravar', handler: function () {
              var v = function (id) { return modal.down('#' + id).getValue() }
              if (!v('valor') || !modal.down('#parcelas').isValid())
                return Ext.Msg.alert('Atenção', 'Confira o valor e as parcelas.')
              pedir('/tef/avulsas', { valor: v('valor'), meio: v('meio'), parcelas: v('parcelas'), rede: v('rede'), segurar: v('segurar') }, function () { modal.destroy() })
            },
          },
          { text: 'Fechar', iconCls: 'iza-ico-cancelar', handler: function () { modal.destroy() } },
        ],
      })
      modal.show()
    }

    function cancelar() {
      var o = selecionada()
      if (o)
        Ext.Msg.confirm('Cancelar cobrança', 'Devolver R$ ' + Iza.fmt.real(o.valor) + ' ao cliente?', function (b) {
          if (b === 'yes') pedir('/tef/' + o.id + '/cancelamento')
        })
    }

    function comprovante() {
      var o = selecionada()
      if (!o)
        return
      if (!o.viaCliente && !o.viaLoja)
        return Ext.Msg.alert('Atenção', 'Esta operação não tem comprovante.')
      var pagina = '<style>@page{margin:4mm}pre{font:12px/1.25 Consolas,monospace;margin:0 0 10px}hr{border:0;border-top:1px dashed #000;margin:12px 0}</style>'
        + [o.viaCliente, o.viaLoja].filter(Boolean).map(function (t) { return '<pre>' + Iza.fmt.html(t) + '</pre>' }).join('<hr>')
      var modal = Ext.create('Ext.window.Window', {
        title: 'Comprovante ' + o.numero, iconCls: 'iza-ico-janela', modal: true, width: 370, height: Math.min(540, Ext.getBody().getViewSize().height - 30), layout: 'fit',
        items: [{ xtype: 'component', itemId: 'papel', autoEl: { tag: 'iframe', style: 'border:0;width:100%;height:100%;background:#fff' }, listeners: { afterrender: function (c) { c.el.dom.srcdoc = pagina } } }],
        buttons: [
          { text: 'Imprimir', iconCls: 'iza-ico-gravar', handler: function () { modal.down('#papel').el.dom.contentWindow.print() } },
          { text: 'Fechar', iconCls: 'iza-ico-cancelar', handler: function () { modal.destroy() } },
        ],
      })
      modal.show()
    }

    function decidir(caminho) {
      var o = selecionada()
      if (o) pedir('/tef/' + o.id + '/' + caminho)
    }

    var janela = Iza.desktop.janela({
      title: 'Maquininha', iconCls: 'iza-ico-janela', width: 980, height: 480, layout: 'fit',
      items: [{
        xtype: 'grid', store: store, columnLines: true, emptyText: '<div style="padding:16px;color:#888">Nenhuma operação.</div>',
        listeners: {
          itemdblclick: comprovante,
          selectionchange: function (_m, lista) {
            var o = lista[0] && lista[0].data
            janela.down('#cancelar').setDisabled(!(o && o.avulsa && o.tipo === 'CRT' && o.status === 'CF'))
            var espera = !!(o && o.avulsa && o.status === 'AP')
            janela.down('#confirmar').setDisabled(!espera)
            janela.down('#desfazer').setDisabled(!espera)
          },
        },
        tbar: [
          { text: 'Cobrança avulsa', itemId: 'nova', iconCls: 'iza-ico-novo', tooltip: 'Cobra sem venda: para os testes da homologação', handler: nova },
          { text: 'Comprovante', iconCls: 'iza-ico-detalhar', handler: comprovante },
          { text: 'Cancelar cobrança', itemId: 'cancelar', iconCls: 'iza-ico-cancelar', disabled: true, handler: cancelar },
          { text: 'Confirmar', itemId: 'confirmar', iconCls: 'iza-ico-gravar', disabled: true, handler: function () { decidir('confirmacao') } },
          { text: 'Desfazer', itemId: 'desfazer', iconCls: 'iza-ico-cancelar', disabled: true, handler: function () { decidir('desfazimento') } },
          { text: 'Administrativo', itemId: 'administrativo', iconCls: 'iza-ico-detalhar', tooltip: 'O menu do PayGo: teste de comunicação, relatórios, reimpressão', handler: function () { pedir('/tef/administrativas') } },
          '->', { text: 'Atualizar', iconCls: 'iza-ico-buscar', handler: carregar },
        ],
        columns: [
          { text: 'Nº', dataIndex: 'numero', width: 90 },
          { text: 'Data', dataIndex: 'data', width: 120, renderer: function (d) { return Iza.fmt.data(d.dia) + ' ' + String(d.hora || '').slice(0, 5) } },
          { text: 'Tipo', dataIndex: 'tipo', width: 100, renderer: function (t) { return TIPO[t] || t } },
          { text: 'Pagamento', dataIndex: 'meio', width: 85, renderer: function (_v, _m, r) { return pagamento(r.data) } },
          { text: 'Valor', dataIndex: 'valor', width: 85, align: 'right', renderer: function (v) { return v ? Iza.fmt.real(v) : '' } },
          { text: 'Situação', dataIndex: 'status', width: 170, renderer: selo },
          { text: 'NSU', dataIndex: 'nsu', width: 90, renderer: Iza.fmt.html },
          { text: 'Mensagem', dataIndex: 'mensagem', flex: 1, minWidth: 160, renderer: function (v, meta) {
            if (v) meta.tdAttr = 'data-qtip="' + Ext.String.htmlEncode(Iza.fmt.html(v)) + '"'
            return Iza.fmt.html(v)
          } },
        ],
        bbar: [{ xtype: 'tbtext', itemId: 'situacao', text: '' }],
      }],
      listeners: { destroy: function () { clearTimeout(relogio) } },
    })
    janela.carregar = carregar
    aberta = janela
    carregar()
    return janela
  }

  Iza.desktop.registrar('maquininha', abrir)
  return { abrir: abrir }
})()
