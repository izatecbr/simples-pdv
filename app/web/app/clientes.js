// Manutenção de Clientes (Simples PDV): filtro, grid paginado pela API (/clientes), Novo, Alterar, Detalhar e
// Adicionais (a anotação rápida, ex.: galões x validades). O cadastro tem os mesmos campos do izapay-web, com o
// endereço pelo CEP + número (Enter no número)
window.Iza = window.Iza || {}

Iza.clientes = (function () {
  var aberta = null

  // ─── a janela da listagem ───
  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }

    var store = Ext.create('Ext.data.Store', {
      fields: ['id', 'nome', 'cpfCnpj', 'email', 'aniversario', 'celular', 'domicilio', 'aviso', 'adicionais'],
      pageSize: 25,
      remoteSort: false,
      proxy: {
        type: 'ajax',
        url: Iza.api.BASE + '/clientes',
        noCache: false,
        // a API pagina com page (0-based) e size; o Ext manda o page dele (1-based) no beforeload
        pageParam: '',
        startParam: '',
        limitParam: 'size',
        reader: { type: 'json', rootProperty: 'body', totalProperty: 'page.totalElements' },
        listeners: {
          exception: function (_p, resposta) {
            if (resposta.status === 401)
              Iza.sessao.expirou()
          },
        },
      },
      listeners: {
        beforeload: function (s, operacao) {
          var proxy = s.getProxy()
          proxy.setHeaders(Iza.api.cabecalhos())
          proxy.setExtraParam('page', operacao.getPage() - 1)
          proxy.setExtraParam('localiza', janela.down('#localiza').getValue().trim() || undefined)
        },
        load: function (s) {
          janela.down('#total').setText(s.getTotalCount() + ' Registro(s) Encontrado(s)')
        },
      },
    })

    var selecionado = function () {
      return janela.down('grid').getSelection()[0]
    }
    var exigir = function (acao) {
      var registro = selecionado()
      if (!registro)
        return Ext.Msg.alert('Atenção', 'Selecione um cliente na lista.')
      acao(registro.getData())
    }
    var buscar = function () { store.loadPage(1) }

    var janela = Iza.desktop.janela({
      title: 'Manutenção de Clientes',
      iconCls: 'iza-ico-janela',
      width: 980,
      height: 540,
      x: 12,
      y: 12,
      layout: 'border',
      items: [
        {
          region: 'north', xtype: 'form', bodyPadding: '8 10 4 10', border: false, cls: 'iza-filtro',
          layout: { type: 'hbox', align: 'middle' },
          items: [
            {
              xtype: 'textfield', itemId: 'localiza', fieldLabel: 'Nome, CPF/CNPJ ou Celular', labelWidth: 170, width: 520,
              enableKeyEvents: true,
              listeners: { specialkey: function (_c, e) { if (e.getKey() === e.ENTER) buscar() } },
            },
            { xtype: 'button', text: 'Buscar', iconCls: 'iza-ico-buscar', margin: '0 0 0 8', handler: buscar },
            {
              xtype: 'button', text: 'Limpar', margin: '0 0 0 6',
              handler: function () { janela.down('#localiza').setValue(''); buscar() },
            },
          ],
        },
        {
          region: 'center', xtype: 'grid', store: store, columnLines: true, cls: 'iza-grid',
          tbar: [
            { text: 'Novo', iconCls: 'iza-ico-novo', handler: function () { formulario(null, false, buscar) } },
            { text: 'Alterar', iconCls: 'iza-ico-alterar', handler: function () { exigir(function (c) { formulario(c, false, buscar) }) } },
            { text: 'Detalhar', iconCls: 'iza-ico-detalhar', handler: function () { exigir(function (c) { formulario(c, true) }) } },
            '-',
            { text: 'Adicionais', iconCls: 'iza-ico-nota', handler: function () { exigir(function (c) { adicionais(c, buscar) }) } },
          ],
          columns: [
            { text: 'ID', dataIndex: 'id', width: 60, align: 'right' },
            { text: 'Nome', dataIndex: 'nome', flex: 2, minWidth: 180, renderer: Iza.fmt.html },
            { text: 'CPF/CNPJ', dataIndex: 'cpfCnpj', width: 140, renderer: function (v) { return Iza.fmt.cpfCnpj(v) } },
            {
              text: 'Celular', dataIndex: 'celular', width: 130,
              renderer: function (v) { return v ? Iza.fmt.celular(v.numero) + (v.whatsapp ? ' <span class="iza-zap" title="WhatsApp">●</span>' : '') : '' },
            },
            { text: 'E-mail', dataIndex: 'email', width: 180, hidden: true, renderer: Iza.fmt.html },
            {
              text: 'Endereço', dataIndex: 'domicilio', flex: 2, minWidth: 160,
              renderer: function (d) { return d ? Iza.fmt.html([d.endereco, d.numero].filter(Boolean).join(', ')) : '' },
            },
            {
              text: 'Adicionais', dataIndex: 'adicionais', flex: 1, minWidth: 140,
              renderer: function (v, meta) {
                if (v)
                  meta.tdAttr = 'data-qtip="' + Ext.String.htmlEncode(Ext.String.htmlEncode(v)) + '"'
                return Iza.fmt.html(v)
              },
            },
          ],
          listeners: {
            itemdblclick: function (_g, registro) { formulario(registro.getData(), false, buscar) },
          },
          bbar: {
            xtype: 'pagingtoolbar', store: store, displayInfo: false,
            items: ['->', { xtype: 'tbtext', itemId: 'total', text: '' }],
          },
        },
      ],
    })
    aberta = janela
    janela.on('show', function () { janela.down('#localiza').focus(false, 50) }, null, { single: true })
    buscar()
    return janela
  }

  // ─── Adicionais: um campo só (até 80 letras) ───
  function adicionais(cliente, depois) {
    var janela = Ext.create('Ext.window.Window', {
      title: 'Adicionais · ' + Ext.String.htmlEncode(cliente.nome),
      modal: true,
      width: 440,
      bodyPadding: 12,
      layout: 'anchor',
      items: [
        { xtype: 'component', html: 'Uma anotação rápida que aparece também nos pedidos do cliente (ex.: para separar).', margin: '0 0 8 0', cls: 'iza-dica' },
        {
          xtype: 'textfield', itemId: 'texto', anchor: '100%', maxLength: 80, enforceMaxLength: true,
          emptyText: 'Ex.: Galões: 1 x 2028, 2 x 2027', value: cliente.adicionais || '',
        },
      ],
      buttons: [
        {
          text: 'Gravar', iconCls: 'iza-ico-gravar', handler: function () {
            janela.setLoading('Gravando...')
            Iza.api.patch('/clientes/' + cliente.id + '/adicionais', { adicionais: janela.down('#texto').getValue().trim() })
              .then(function (resposta) {
                janela.setLoading(false)
                if (!resposta.success)
                  return Iza.api.falha(resposta, 'Erro ao gravar os adicionais.')
                Ext.toast('Adicionais gravados', null, 'br')
                janela.destroy()
                depois && depois()
              })
          },
        },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })
    janela.show()
    janela.down('#texto').focus(true, 100)
  }

  // ─── Cadastro: Novo (cliente nulo), Alterar ou Detalhar (somente leitura) ───
  function formulario(cliente, leitura, depois) {
    var c = cliente || {}
    var d = c.domicilio || {}
    var a = c.aviso || {}
    var ibge = d.ibge

    var janela = Ext.create('Ext.window.Window', {
      title: !cliente ? 'Novo Cliente' : (leitura ? 'Detalhe do Cliente #' : 'Alterar Cliente #') + c.id,
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 640,
      bodyPadding: 12,
      layout: 'anchor',
      defaults: { anchor: '100%', labelWidth: 110, readOnly: leitura },
      items: [
        { xtype: 'textfield', itemId: 'nome', fieldLabel: 'Nome *', value: c.nome || '', maxLength: 80, enforceMaxLength: true },
        {
          xtype: 'fieldcontainer', fieldLabel: 'Celular *', layout: 'hbox',
          items: [
            { xtype: 'textfield', itemId: 'celular', width: 170, value: Iza.fmt.celular(c.celular && c.celular.numero), readOnly: leitura, emptyText: '(00) 00000-0000', listeners: { blur: function (f) { f.setValue(Iza.fmt.celular(f.getValue())) } } },
            { xtype: 'checkbox', itemId: 'whatsapp', boxLabel: 'WhatsApp', margin: '0 0 0 12', checked: cliente ? !!(c.celular && c.celular.whatsapp) : true, readOnly: leitura },
          ],
        },
        {
          xtype: 'fieldcontainer', fieldLabel: 'CPF/CNPJ', layout: 'hbox',
          items: [
            { xtype: 'textfield', itemId: 'cpfCnpj', width: 170, value: Iza.fmt.cpfCnpj(c.cpfCnpj), readOnly: leitura, listeners: { blur: function (f) { f.setValue(Iza.fmt.cpfCnpj(f.getValue())) } } },
            { xtype: 'izadata', itemId: 'aniversario', fieldLabel: 'Aniversário', labelWidth: 80, margin: '0 0 0 16', width: 210, value: c.aniversario ? Ext.Date.parse(c.aniversario, 'Y-m-d') : null, readOnly: leitura },
          ],
        },
        { xtype: 'textfield', itemId: 'email', fieldLabel: 'E-mail', vtype: 'email', value: c.email || '' },
        {
          xtype: 'checkboxgroup', fieldLabel: 'Avisar', columns: 2, vertical: false,
          items: [
            { boxLabel: 'Aniversário', itemId: 'avsAniversario', checked: !!a.aniversario, readOnly: leitura },
            { boxLabel: 'Anúncios', itemId: 'avsAnuncio', checked: !!a.anuncio, readOnly: leitura },
          ],
        },
        {
          xtype: 'fieldset', title: 'Endereço', defaults: { anchor: '100%', labelWidth: 98, readOnly: leitura },
          items: [
            {
              xtype: 'fieldcontainer', fieldLabel: 'CEP', layout: 'hbox',
              items: [
                { xtype: 'textfield', itemId: 'cep', width: 110, value: Iza.fmt.cep(d.cep), readOnly: leitura, listeners: { blur: function (f) { f.setValue(Iza.fmt.cep(f.getValue())) } } },
                {
                  xtype: 'textfield', itemId: 'numero', fieldLabel: 'Número', labelWidth: 56, margin: '0 0 0 12', width: 170,
                  value: d.numero || '', readOnly: leitura, emptyText: 'S/N', enableKeyEvents: true,
                  // Enter no número busca o endereço pelo CEP (a API completa pelo ViaCEP, com o IBGE)
                  listeners: { specialkey: function (_f, e) { if (e.getKey() === e.ENTER) buscarEndereco() } },
                },
                { xtype: 'button', text: 'Buscar endereço', iconCls: 'iza-ico-buscar', margin: '0 0 0 8', hidden: leitura, handler: function () { buscarEndereco() } },
              ],
            },
            { xtype: 'textfield', itemId: 'endereco', fieldLabel: 'Endereço', value: d.endereco || '', emptyText: 'Preenchido pelo CEP + número' },
            { xtype: 'textfield', itemId: 'referencia', fieldLabel: 'Referência', value: d.referencia || '', emptyText: 'Contato ou ponto de referência' },
          ],
        },
      ],
      buttons: leitura
        ? [{ text: 'Fechar', handler: function () { janela.destroy() } }]
        : [
            { text: 'Gravar', iconCls: 'iza-ico-gravar', handler: gravar },
            { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
          ],
    })
    janela.show()
    if (!leitura)
      janela.down('#nome').focus(false, 100)

    function campo(id) {
      return janela.down('#' + id)
    }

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
      var celular = Iza.fmt.digitos(campo('celular').getValue())
      if (!nome)
        return Ext.Msg.alert('Atenção', 'Informe o nome.')
      if (!celular)
        return Ext.Msg.alert('Atenção', 'Informe o celular.')
      var cep = Iza.fmt.digitos(campo('cep').getValue())
      var aniversario = campo('aniversario').getValue()
      var requisicao = {
        nome: nome,
        cpfCnpj: Iza.fmt.digitos(campo('cpfCnpj').getValue()) || undefined,
        celular: { numero: celular, whatsapp: campo('whatsapp').getValue() },
        aviso: { aniversario: campo('avsAniversario').getValue(), anuncio: campo('avsAnuncio').getValue(), atendimento: true },
        email: campo('email').getValue().trim().toLowerCase() || undefined,
        aniversario: aniversario ? Ext.Date.format(aniversario, 'Y-m-d') : undefined,
        domicilio: cep
          ? { cep: cep, numero: campo('numero').getValue().trim(), endereco: campo('endereco').getValue().trim(), ibge: ibge, referencia: campo('referencia').getValue().trim() || undefined }
          : null,
      }
      janela.setLoading('Gravando...')
      var chamada = cliente ? Iza.api.put('/clientes/' + cliente.id, requisicao) : Iza.api.post('/clientes', requisicao)
      chamada.then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao gravar o cliente.')
        Ext.toast(cliente ? 'Cliente atualizado' : 'Cliente incluído', null, 'br')
        janela.destroy()
        depois && depois()
      })
    }
  }

  Iza.desktop.registrar('clientes', abrir)
  return { abrir: abrir }
})()
