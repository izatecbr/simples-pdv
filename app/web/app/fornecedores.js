// Fornecedores (Simples PDV): lista e cadastro (nome, CPF/CNPJ, contato e endereço pelo CEP). O fornecedor também
// nasce sozinho na importação da nota de compra (pelo CNPJ do emitente)
window.Iza = window.Iza || {}

Iza.fornecedores = (function () {
  var aberta = null

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var store = Iza.api.storePaginado('/fornecedores', ['id', 'nome', 'cpfCnpj', 'email', 'celular', 'domicilio'],
      function () { return { localiza: janela.down('#localiza').getValue().trim(), sort: 'nome' } })
    store.on('load', function (s) { janela.down('#total').setText(s.getTotalCount() + ' fornecedor(es)') })
    var buscar = function () { store.loadPage(1) }
    var selecionado = function () { return janela.down('grid').getSelection()[0] }

    var janela = Iza.desktop.janela({
      title: 'Fornecedores',
      iconCls: 'iza-ico-janela',
      width: 900,
      height: 500,
      layout: 'border',
      items: [
        {
          region: 'north', xtype: 'form', bodyPadding: '8 10 4 10', border: false, cls: 'iza-filtro',
          layout: { type: 'hbox', align: 'middle' },
          items: [
            {
              xtype: 'textfield', itemId: 'localiza', fieldLabel: 'Nome, CPF/CNPJ ou Celular', labelWidth: 170, width: 520,
              listeners: { specialkey: function (_c, e) { if (e.getKey() === e.ENTER) buscar() } },
            },
            { xtype: 'button', text: 'Buscar', iconCls: 'iza-ico-buscar', margin: '0 0 0 8', handler: buscar },
          ],
        },
        {
          region: 'center', xtype: 'grid', store: store, columnLines: true,
          tbar: [
            { text: 'Novo', iconCls: 'iza-ico-novo', handler: function () { formulario(null, buscar) } },
            {
              text: 'Alterar', iconCls: 'iza-ico-alterar', handler: function () {
                var r = selecionado()
                if (!r)
                  return Ext.Msg.alert('Atenção', 'Selecione um fornecedor na lista.')
                formulario(r.getData(), buscar)
              },
            },
          ],
          columns: [
            { text: 'ID', dataIndex: 'id', width: 60, align: 'right' },
            { text: 'Nome', dataIndex: 'nome', flex: 2, minWidth: 220, renderer: Iza.fmt.html },
            { text: 'CPF/CNPJ', dataIndex: 'cpfCnpj', width: 150, renderer: function (v) { return Iza.fmt.cpfCnpj(v) } },
            { text: 'Celular', dataIndex: 'celular', width: 130, renderer: function (v) { return v ? Iza.fmt.celular(v.numero) : '' } },
            { text: 'E-mail', dataIndex: 'email', width: 180, renderer: Iza.fmt.html },
            {
              text: 'Endereço', dataIndex: 'domicilio', flex: 2, minWidth: 180,
              renderer: function (d) { return d ? Iza.fmt.html([d.endereco, d.numero].filter(Boolean).join(', ')) : '' },
            },
          ],
          listeners: { itemdblclick: function (_g, r) { formulario(r.getData(), buscar) } },
          bbar: { xtype: 'pagingtoolbar', store: store, items: ['->', { xtype: 'tbtext', itemId: 'total', text: '' }] },
        },
      ],
    })
    aberta = janela
    buscar()
    return janela
  }

  function formulario(fornecedor, depois) {
    var f = fornecedor || {}
    var d = f.domicilio || {}
    var ibge = d.ibge
    var janela = Ext.create('Ext.window.Window', {
      title: fornecedor ? 'Alterar Fornecedor #' + f.id : 'Novo Fornecedor',
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 600,
      bodyPadding: 12,
      layout: 'anchor',
      defaults: { anchor: '100%', labelWidth: 100 },
      items: [
        { xtype: 'textfield', itemId: 'nome', fieldLabel: 'Nome *', value: f.nome || '', maxLength: 100, enforceMaxLength: true },
        { xtype: 'textfield', itemId: 'cpfCnpj', fieldLabel: 'CPF/CNPJ', value: Iza.fmt.cpfCnpj(f.cpfCnpj), listeners: { blur: function (c) { c.setValue(Iza.fmt.cpfCnpj(c.getValue())) } } },
        { xtype: 'textfield', itemId: 'email', fieldLabel: 'E-mail', vtype: 'email', value: f.email || '' },
        {
          xtype: 'fieldcontainer', fieldLabel: 'Celular', layout: 'hbox',
          items: [
            { xtype: 'textfield', itemId: 'celular', width: 170, value: Iza.fmt.celular(f.celular && f.celular.numero), listeners: { blur: function (c) { c.setValue(Iza.fmt.celular(c.getValue())) } } },
            { xtype: 'checkbox', itemId: 'whatsapp', boxLabel: 'WhatsApp', margin: '0 0 0 12', checked: !!(f.celular && f.celular.whatsapp) },
          ],
        },
        {
          xtype: 'fieldset', title: 'Endereço', defaults: { anchor: '100%', labelWidth: 88 },
          items: [
            {
              xtype: 'fieldcontainer', fieldLabel: 'CEP', layout: 'hbox',
              items: [
                { xtype: 'textfield', itemId: 'cep', width: 110, value: Iza.fmt.cep(d.cep), listeners: { blur: function (c) { c.setValue(Iza.fmt.cep(c.getValue())) } } },
                { xtype: 'textfield', itemId: 'numero', fieldLabel: 'Número', labelWidth: 56, margin: '0 0 0 12', width: 170, value: d.numero || '', listeners: { specialkey: function (_c, e) { if (e.getKey() === e.ENTER) buscarEndereco() } } },
                { xtype: 'button', text: 'Buscar endereço', iconCls: 'iza-ico-buscar', margin: '0 0 0 8', handler: function () { buscarEndereco() } },
              ],
            },
            { xtype: 'textfield', itemId: 'endereco', fieldLabel: 'Endereço', value: d.endereco || '' },
            { xtype: 'textfield', itemId: 'referencia', fieldLabel: 'Referência', value: d.referencia || '' },
          ],
        },
      ],
      buttons: [
        { text: 'Gravar', iconCls: 'iza-ico-gravar', handler: gravar },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })
    janela.show()
    janela.down('#nome').focus(false, 100)
    var campo = function (id) { return janela.down('#' + id) }

    function buscarEndereco() {
      var cep = Iza.fmt.digitos(campo('cep').getValue())
      var numero = campo('numero').getValue().trim()
      if (cep.length !== 8 || !numero)
        return Ext.Msg.alert('Atenção', 'Informe o CEP (8 dígitos) e o número.')
      janela.setLoading('Buscando o endereço...')
      Iza.api.get('/ceps/domicilio/' + cep + '--' + encodeURIComponent(numero)).then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'CEP não localizado.')
        campo('endereco').setValue((resposta.body && resposta.body.endereco) || '')
        ibge = resposta.body && resposta.body.ibge
      })
    }

    function gravar() {
      var nome = campo('nome').getValue().trim()
      if (!nome)
        return Ext.Msg.alert('Atenção', 'Informe o nome.')
      var cep = Iza.fmt.digitos(campo('cep').getValue())
      var celular = Iza.fmt.digitos(campo('celular').getValue())
      var requisicao = {
        nome: nome,
        cpfCnpj: Iza.fmt.digitos(campo('cpfCnpj').getValue()) || null,
        email: campo('email').getValue().trim().toLowerCase() || null,
        celular: celular ? { numero: celular, whatsapp: campo('whatsapp').getValue() } : null,
        domicilio: cep ? { cep: cep, numero: campo('numero').getValue().trim(), endereco: campo('endereco').getValue().trim(), ibge: ibge, referencia: campo('referencia').getValue().trim() || null } : null,
      }
      janela.setLoading('Gravando...')
      var chamada = fornecedor ? Iza.api.put('/fornecedores/' + fornecedor.id, requisicao) : Iza.api.post('/fornecedores', requisicao)
      chamada.then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao gravar o fornecedor.')
        Ext.toast(fornecedor ? 'Fornecedor atualizado' : 'Fornecedor incluído', null, 'br')
        janela.destroy()
        depois && depois()
      })
    }
  }

  Iza.desktop.registrar('fornecedores', abrir)
  return { abrir: abrir }
})()
