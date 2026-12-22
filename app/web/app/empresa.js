// Sistema › Empresa (núcleo novo, só o administrador), em duas abas. Usuários: quem entra no sistema. Dados: os dados da empresa da instalação. O CNPJ é o destinatário que as notas de compra
// precisam ter, o mesmo cadastrado no serviço de notas (é lá que fica o certificado)
window.Iza = window.Iza || {}

Iza.empresa = (function () {
  var aberta = null
  var UFS = ['AC', 'AL', 'AM', 'AP', 'BA', 'CE', 'DF', 'ES', 'GO', 'MA', 'MG', 'MS', 'MT', 'PA', 'PB', 'PE', 'PI', 'PR', 'RJ', 'RN', 'RO', 'RR', 'RS', 'SC', 'SE', 'SP', 'TO']

  // ─── o usuário: novo (com a senha) ou alterar (nome, perfil e situação) ───
  function usuario(u, depois) {
    var novo = !u
    u = u || {}
    var senha = { xtype: 'textfield', inputType: 'password', hidden: !novo }
    var form = Ext.create('Ext.window.Window', {
      title: novo ? 'Novo usuário' : 'Alterar usuário: ' + Iza.fmt.html(u.login), iconCls: 'iza-ico-janela', modal: true, width: 440, bodyPadding: 12,
      layout: 'anchor', defaults: { anchor: '100%', labelWidth: 110 },
      items: [
        { xtype: 'textfield', itemId: 'login', fieldLabel: 'Login *', value: u.login || '', readOnly: !novo, maxLength: 70, enforceMaxLength: true, emptyText: 'ex.: maria (sem espaço)' },
        { xtype: 'textfield', itemId: 'nome', fieldLabel: 'Nome *', value: u.nome || '', maxLength: 70, enforceMaxLength: true },
        Ext.apply({ itemId: 'senha', fieldLabel: 'Senha *', emptyText: 'mínimo 4 caracteres' }, senha),
        Ext.apply({ itemId: 'confirma', fieldLabel: 'Confirme a senha' }, senha),
        { xtype: 'checkbox', itemId: 'admin', boxLabel: 'Administrador (faz tudo)', checked: !!u.admin },
        { xtype: 'component', cls: 'iza-dica', margin: '0 0 6 0', html: 'Sem marcar: notas de compra, produtos (menos o preço), repor estoque e autoatendimento.' },
        { xtype: 'checkbox', itemId: 'inativo', boxLabel: 'Inativo (não consegue entrar)', checked: !!u.inativo, hidden: novo },
      ],
      buttons: [
        { text: 'Gravar', iconCls: 'iza-ico-gravar', handler: gravar },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { form.destroy() } },
      ],
    })
    form.show()
    form.down(novo ? '#login' : '#nome').focus(false, 100)

    function gravar() {
      var v = function (id) { return form.down('#' + id).getValue() }
      var dados = { login: v('login').trim(), nome: v('nome').trim(), admin: v('admin'), inativo: v('inativo') }
      if (!dados.login || !dados.nome)
        return Ext.Msg.alert('Atenção', 'Informe o login e o nome.')
      if (novo) {
        if (v('senha') !== v('confirma'))
          return Ext.Msg.alert('Atenção', 'A confirmação não confere com a senha.')
        dados.senha = v('senha')
      }
      enviar(form, novo ? Iza.api.post('/usuarios', dados) : Iza.api.put('/usuarios/' + u.id, dados), 'Usuário gravado', depois)
    }
  }

  function senha(u) {
    var campo = { xtype: 'textfield', inputType: 'password' }
    var form = Ext.create('Ext.window.Window', {
      title: 'Definir senha: ' + Iza.fmt.html(u.login), iconCls: 'iza-ico-janela', modal: true, width: 380, bodyPadding: 12,
      layout: 'anchor', defaults: { anchor: '100%', labelWidth: 110 },
      items: [Ext.apply({ itemId: 'nova', fieldLabel: 'Nova senha', emptyText: 'mínimo 4 caracteres' }, campo), Ext.apply({ itemId: 'confirma', fieldLabel: 'Confirme' }, campo)],
      buttons: [
        {
          text: 'Gravar', iconCls: 'iza-ico-gravar', handler: function () {
            var nova = form.down('#nova').getValue()
            if (nova !== form.down('#confirma').getValue())
              return Ext.Msg.alert('Atenção', 'A confirmação não confere com a senha.')
            enviar(form, Iza.api.patch('/usuarios/' + u.id + '/senha', { nova: nova }), 'Senha definida')
          },
        },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { form.destroy() } },
      ],
    })
    form.show()
    form.down('#nova').focus(false, 100)
  }

  function enviar(form, chamada, sucesso, depois) {
    form.setLoading('Gravando...')
    chamada.then(function (resposta) {
      if (form.destroyed) return
      form.setLoading(false)
      if (!resposta.success)
        return Iza.api.falha(resposta, 'Erro ao gravar.')
      form.destroy()
      Ext.toast(sucesso, null, 'br')
      if (depois) depois()
    })
  }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var usuarios = Ext.create('Ext.data.Store', { fields: ['id', 'login', 'nome', 'admin', 'inativo'] })
    var comUsuario = function (acao) {
      return function () {
        var r = janela.down('#usuarios').getSelection()[0]
        if (!r)
          return Ext.Msg.alert('Atenção', 'Selecione um usuário na lista.')
        acao(r.getData(), carregarUsuarios)
      }
    }
    var janela = Iza.desktop.janela({
      title: 'Empresa',
      iconCls: 'iza-ico-janela',
      width: 640,
      height: 420,
      layout: 'fit',
      items: [{
        xtype: 'tabpanel', itemId: 'abas', plain: true, border: false,
        items: [
          {
            title: 'Dados', xtype: 'form', itemId: 'form', bodyPadding: 14, scrollable: 'y', layout: 'anchor', defaults: { anchor: '100%', labelWidth: 130 },
            items: [
              { xtype: 'textfield', itemId: 'cnpj', fieldLabel: 'CNPJ *', maxLength: 18, emptyText: 'só os números ou com a máscara' },
              { xtype: 'textfield', itemId: 'razao', fieldLabel: 'Razão social *', maxLength: 100 },
              { xtype: 'textfield', itemId: 'fantasia', fieldLabel: 'Nome fantasia', maxLength: 100 },
              { xtype: 'textfield', itemId: 'ie', fieldLabel: 'Inscrição estadual', maxLength: 20, anchor: '60%' },
              { xtype: 'combo', itemId: 'uf', fieldLabel: 'UF *', store: UFS, editable: false, forceSelection: true, anchor: '45%' },
            ],
            buttons: [{ text: 'Gravar', iconCls: 'iza-ico-gravar', handler: function () { gravar() } }],
          },
          {
            // só depois da empresa cadastrada: o usuário é dela
            title: 'Usuários', xtype: 'grid', itemId: 'usuarios', store: usuarios, columnLines: true, disabled: true,
            emptyText: '<div style="padding:16px;color:#888">Só o administrador (admin) entra no sistema. Use Novo para cadastrar os outros.</div>',
            tbar: [
              { text: 'Novo', iconCls: 'iza-ico-novo', handler: function () { usuario(null, carregarUsuarios) } },
              { text: 'Alterar', iconCls: 'iza-ico-alterar', handler: comUsuario(usuario) },
              { text: 'Definir senha', iconCls: 'iza-ico-detalhar', handler: comUsuario(senha) },
            ],
            columns: [
              { text: 'Login', dataIndex: 'login', width: 160, renderer: Iza.fmt.html },
              { text: 'Nome', dataIndex: 'nome', flex: 1, renderer: Iza.fmt.html },
              { text: 'Administrador', dataIndex: 'admin', width: 110, renderer: function (a) { return a ? 'Sim' : 'Não' } },
              { text: 'Situação', dataIndex: 'inativo', width: 90, renderer: function (i) { return i ? '<span style="color:#c0392b">Inativo</span>' : 'Ativo' } },
            ],
            listeners: { activate: carregarUsuarios, itemdblclick: function (_g, r) { usuario(r.getData(), carregarUsuarios) } },
          },
        ],
      }],
    })
    var campo = function (id) { return janela.down('#' + id) }

    function carregarUsuarios() {
      Iza.api.get('/usuarios').then(function (resposta) {
        if (janela.destroyed) return
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar os usuários.')
        usuarios.loadData(resposta.body || [])
      })
    }

    function gravar() {
      var requisicao = {
        cnpj: campo('cnpj').getValue(), razao: campo('razao').getValue(), fantasia: campo('fantasia').getValue(),
        ie: campo('ie').getValue(), uf: campo('uf').getValue(),
      }
      janela.setLoading('Gravando...')
      Iza.api.put('/empresa', requisicao).then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao gravar a empresa.')
        var e = resposta.body
        Iza.desktop.atualizarEmpresa({ id: e.id, nome: e.fantasia || e.razao, cnpj: e.cnpj })
        campo('usuarios').enable()
        Ext.toast('Empresa gravada', null, 'br')
      })
    }

    janela.setLoading('Carregando...')
    Iza.api.get('/empresa').then(function (resposta) {
      if (janela.destroyed) return
      janela.setLoading(false)
      var e = resposta.success && resposta.body
      if (!e)
        return campo('cnpj').focus(false, 100)
      campo('usuarios').enable()
      campo('cnpj').setValue(Iza.fmt.cpfCnpj(e.cnpj))
      campo('razao').setValue(e.razao)
      campo('fantasia').setValue(e.fantasia)
      campo('ie').setValue(e.ie)
      campo('uf').setValue(e.uf)
    })
    aberta = janela
    return janela
  }

  Iza.desktop.registrar('empresa', abrir)
  return { abrir: abrir }
})()
