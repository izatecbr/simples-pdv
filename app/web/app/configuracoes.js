// Configurações (Simples PDV, só admin): uma janela com as abas Empresa (os dados da loja), Usuários (quem entra:
// administrador ou operador do caixa) e Aparência (o tema). E a troca da própria senha, para todos, pelo menu Iniciar
window.Iza = window.Iza || {}

Iza.configuracoes = (function () {
  var aberta = null

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var usuarios = Ext.create('Ext.data.Store', { fields: ['id', 'login', 'nome', 'admin', 'inativo', 'meta'] })
    var selecionado = function () { return janela.down('#usuarios').getSelection()[0] }
    var campo = function (id) { return janela.down('#' + id) }

    var janela = Iza.desktop.janela({
      title: 'Configurações',
      iconCls: 'iza-ico-janela',
      maximized: false,
      width: 760,
      height: 520,
      layout: 'fit',
      items: [{
        xtype: 'tabpanel', itemId: 'abas', plain: true,
        items: [
          // ─── Empresa ───
          {
            title: 'Empresa', itemId: 'empresa', xtype: 'form', bodyPadding: 14, scrollable: true,
            layout: 'anchor', defaults: { anchor: '100%', labelWidth: 120 },
            items: [
              { xtype: 'component', cls: 'iza-dica', html: 'Os dados da sua loja. O nome fantasia aparece na barra de tarefas e nos impressos.', margin: '0 0 10 0' },
              { xtype: 'textfield', itemId: 'nome', fieldLabel: 'Razão social *', maxLength: 80, enforceMaxLength: true },
              { xtype: 'textfield', itemId: 'fantasia', fieldLabel: 'Nome fantasia', maxLength: 80, enforceMaxLength: true, emptyText: 'Vazio = a razão social' },
              {
                xtype: 'fieldcontainer', fieldLabel: 'CPF/CNPJ', layout: 'hbox',
                items: [
                  { xtype: 'textfield', itemId: 'cpfCnpj', width: 190, listeners: { blur: function (f) { f.setValue(Iza.fmt.cpfCnpj(f.getValue())) } } },
                  { xtype: 'textfield', itemId: 'telefone', fieldLabel: 'Telefone', labelWidth: 64, margin: '0 0 0 16', width: 240, listeners: { blur: function (f) { f.setValue(Iza.fmt.celular(f.getValue())) } } },
                ],
              },
              { xtype: 'textfield', itemId: 'email', fieldLabel: 'E-mail', vtype: 'email', maxLength: 80, enforceMaxLength: true },
              { xtype: 'component', html: '<b>Endereço</b>', margin: '10 0 6 0' },
              {
                xtype: 'fieldcontainer', fieldLabel: 'CEP', layout: 'hbox',
                items: [
                  {
                    xtype: 'textfield', itemId: 'cep', width: 110, inputAttrTpl: 'inputmode="numeric"',
                    listeners: {
                      blur: function (f) { f.setValue(Iza.fmt.cep(f.getValue())) },
                      specialkey: function (_f, e) { if (e.getKey() === e.ENTER) buscarCep() },
                    },
                  },
                  { xtype: 'button', text: 'Buscar endereço', iconCls: 'iza-ico-buscar', margin: '0 0 0 8', handler: function () { buscarCep() } },
                ],
              },
              {
                xtype: 'fieldcontainer', fieldLabel: 'Logradouro', layout: 'hbox',
                items: [
                  { xtype: 'textfield', itemId: 'logradouro', flex: 1, maxLength: 80, enforceMaxLength: true },
                  { xtype: 'textfield', itemId: 'numero', fieldLabel: 'Nº', labelWidth: 24, margin: '0 0 0 12', width: 110, maxLength: 10, enforceMaxLength: true },
                ],
              },
              {
                xtype: 'fieldcontainer', fieldLabel: 'Complemento', layout: 'hbox',
                items: [
                  { xtype: 'textfield', itemId: 'complemento', flex: 1, maxLength: 40, enforceMaxLength: true },
                  { xtype: 'textfield', itemId: 'bairro', fieldLabel: 'Bairro', labelWidth: 44, margin: '0 0 0 12', flex: 1, maxLength: 40, enforceMaxLength: true },
                ],
              },
              {
                xtype: 'fieldcontainer', fieldLabel: 'Cidade', layout: 'hbox',
                items: [
                  { xtype: 'textfield', itemId: 'cidade', flex: 1, maxLength: 80, enforceMaxLength: true },
                  { xtype: 'textfield', itemId: 'uf', fieldLabel: 'UF', labelWidth: 24, margin: '0 0 0 12', width: 80, maxLength: 2, enforceMaxLength: true, fieldStyle: 'text-transform:uppercase' },
                ],
              },
            ],
            buttons: [{ text: 'Gravar', iconCls: 'iza-ico-gravar', handler: function () { gravarEmpresa() } }],
          },
          // ─── Usuários ───
          {
            title: 'Usuários', layout: 'fit',
            items: [{
              xtype: 'grid', itemId: 'usuarios', store: usuarios, columnLines: true,
              tbar: [
                { text: 'Novo', iconCls: 'iza-ico-novo', handler: function () { usuario(null, carregarUsuarios) } },
                {
                  text: 'Alterar', iconCls: 'iza-ico-alterar', handler: function () {
                    if (!selecionado())
                      return Ext.Msg.alert('Atenção', 'Selecione um usuário na lista.')
                    usuario(selecionado().getData(), carregarUsuarios)
                  },
                },
                {
                  text: 'Definir senha', iconCls: 'iza-ico-detalhar', handler: function () {
                    if (!selecionado())
                      return Ext.Msg.alert('Atenção', 'Selecione um usuário na lista.')
                    senha(selecionado().getData())
                  },
                },
                '->',
                { xtype: 'tbtext', html: '<span class="iza-dica">Administrador faz tudo; operador do caixa usa só o PDV</span>' },
              ],
              columns: [
                { text: 'Login', dataIndex: 'login', width: 160, renderer: Iza.fmt.html },
                {
                  text: 'Nome', dataIndex: 'nome', flex: 1,
                  renderer: function (v, _m, r) { return r.get('inativo') ? '<span style="color:#999;text-decoration:line-through">' + Iza.fmt.html(v) + '</span>' : Iza.fmt.html(v) },
                },
                { text: 'Perfil', dataIndex: 'admin', width: 150, renderer: function (a) { return a ? 'Administrador' : 'Operador do caixa' } },
                { text: 'Meta/mês', dataIndex: 'meta', width: 110, align: 'right', tooltip: 'Meta de vendas do mês como atendente (Performance › Atendentes)', renderer: function (v) { return v ? Iza.fmt.real(v) : '<span style="color:#999">—</span>' } },
                { text: 'Situação', dataIndex: 'inativo', width: 90, renderer: function (i) { return i ? '<span style="color:#c0392b">Inativo</span>' : 'Ativo' } },
              ],
              listeners: { itemdblclick: function (_g, r) { usuario(r.getData(), carregarUsuarios) } },
            }],
          },
          // ─── Aparência ───
          {
            title: 'Aparência', bodyPadding: 14,
            items: [
              { xtype: 'component', cls: 'iza-dica', html: 'O tema vale para este navegador. Ao trocar, a página recarrega.', margin: '0 0 12 0' },
              { xtype: 'component', itemId: 'temas', html: temasHtml() },
            ],
            listeners: {
              afterrender: function (aba) {
                aba.down('#temas').getEl().on('click', function (e) {
                  var alvo = e.getTarget('[data-tema]')
                  if (alvo)
                    Iza.desktop.trocarTema(alvo.getAttribute('data-tema'))
                })
              },
            },
          },
        ],
      }],
    })
    aberta = janela

    // ─── empresa ───
    function carregarEmpresa() {
      janela.setLoading('Carregando...')
      Iza.api.get('/empresa').then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar os dados da empresa.')
        var e = resposta.body || {}
        var end = e.endereco || {}
        campo('nome').setValue(e.nome || '')
        campo('fantasia').setValue(e.fantasia && e.fantasia !== e.nome ? e.fantasia : '')
        campo('cpfCnpj').setValue(Iza.fmt.cpfCnpj(e.cpfCnpj))
        campo('telefone').setValue(Iza.fmt.celular(e.telefone))
        campo('email').setValue(e.email || '')
        campo('cep').setValue(Iza.fmt.cep(end.cep))
        campo('logradouro').setValue(end.logradouro || '')
        campo('numero').setValue(end.numero || '')
        campo('complemento').setValue(end.complemento || '')
        campo('bairro').setValue(end.bairro || '')
        campo('cidade').setValue(end.cidade || '')
        campo('uf').setValue(end.uf || '')
        campo('empresa').ibge = end.ibge || null
      })
    }

    function buscarCep() {
      var cep = Iza.fmt.digitos(campo('cep').getValue())
      if (cep.length !== 8)
        return Ext.Msg.alert('Atenção', 'Informe o CEP com 8 dígitos.')
      janela.setLoading('Buscando o endereço...')
      Iza.api.get('/ceps/' + cep).then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'CEP não localizado.')
        var c = resposta.body || {}
        campo('logradouro').setValue(c.logradouro || '')
        campo('bairro').setValue(c.bairro || '')
        campo('cidade').setValue(c.localidade || '')
        campo('uf').setValue(c.uf || '')
        campo('empresa').ibge = c.ibge || null
        campo('numero').focus(true, 50)
      })
    }

    function gravarEmpresa() {
      var nome = campo('nome').getValue().trim()
      if (!nome)
        return Ext.Msg.alert('Atenção', 'Informe a razão social (ou o nome completo).')
      var requisicao = {
        nome: nome,
        fantasia: campo('fantasia').getValue().trim() || null,
        cpfCnpj: Iza.fmt.digitos(campo('cpfCnpj').getValue()) || null,
        telefone: Iza.fmt.digitos(campo('telefone').getValue()) || null,
        email: campo('email').getValue().trim() || null,
        endereco: {
          cep: Iza.fmt.digitos(campo('cep').getValue()) || null,
          logradouro: campo('logradouro').getValue().trim() || null,
          numero: campo('numero').getValue().trim() || null,
          complemento: campo('complemento').getValue().trim() || null,
          bairro: campo('bairro').getValue().trim() || null,
          cidade: campo('cidade').getValue().trim() || null,
          uf: campo('uf').getValue().trim().toUpperCase() || null,
          ibge: campo('empresa').ibge || null,
        },
      }
      janela.setLoading('Gravando...')
      Iza.api.put('/empresa', requisicao).then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao gravar os dados da empresa.')
        var e = resposta.body || {}
        // o novo nome já na sessão, na barra de tarefas e no menu Iniciar
        Iza.desktop.atualizarEmpresa({ id: e.id, nome: e.fantasia, cpfCnpj: e.cpfCnpj })
        Ext.toast('Dados da empresa gravados', null, 'br')
      })
    }

    // ─── usuários ───
    function carregarUsuarios() {
      Iza.api.get('/usuarios').then(function (resposta) {
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao carregar os usuários.')
        usuarios.loadData(resposta.body || [])
      })
    }

    carregarEmpresa()
    carregarUsuarios()
    return janela
  }

  // cartões dos temas (o atual marcado)
  function temasHtml() {
    var cartao = function (id, nome, barra, papel, descricao) {
      return '<a href="#" class="cfg-tema' + (window.SIMPLES_TEMA === id ? ' cfg-tema-atual' : '') + '" data-tema="' + id + '">'
        + '<span class="cfg-tema-amostra" style="background:' + papel + '"><span style="background:' + barra + '"></span></span>'
        + '<b>' + nome + (window.SIMPLES_TEMA === id ? ' ✓' : '') + '</b><small>' + descricao + '</small></a>'
    }
    return '<div class="cfg-temas">'
      + cartao('azul', 'Azul', 'linear-gradient(#3c81f3,#1941a5)', 'linear-gradient(160deg,#3a78d8,#173f8a)', 'Ext JS classic')
      + cartao('cinza', 'Cinza', 'linear-gradient(#f0f0f0,#d6d6d6)', 'linear-gradient(160deg,#e9ecef,#c9d1d9 60%,#aebbc8)', 'Ext JS gray')
      + '</div>'
  }

  // ─── cadastro do usuário: novo (com a senha) ou alterar (nome, perfil e situação) ───
  function usuario(u, depois) {
    var novo = !u
    u = u || { admin: false, inativo: false }
    var form = Ext.create('Ext.window.Window', {
      title: novo ? 'Novo usuário' : 'Alterar usuário: ' + u.login,
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 440,
      bodyPadding: 14,
      layout: 'anchor',
      defaults: { anchor: '100%', labelWidth: 110 },
      items: [
        { xtype: 'textfield', itemId: 'login', fieldLabel: 'Login *', value: u.login || '', readOnly: !novo, maxLength: 70, enforceMaxLength: true, emptyText: 'ex.: maria (sem espaço)' },
        { xtype: 'textfield', itemId: 'nome', fieldLabel: 'Nome *', value: u.nome || '', maxLength: 70, enforceMaxLength: true },
        { xtype: 'textfield', itemId: 'senha', fieldLabel: 'Senha *', inputType: 'password', hidden: !novo, emptyText: 'mínimo 4 caracteres' },
        { xtype: 'textfield', itemId: 'confirma', fieldLabel: 'Confirme a senha', inputType: 'password', hidden: !novo },
        {
          xtype: 'radiogroup', itemId: 'perfil', fieldLabel: 'Perfil', columns: 1,
          items: [
            { boxLabel: 'Administrador (faz tudo)', name: 'perfil', inputValue: 'A', checked: !!u.admin },
            { boxLabel: 'Operador do caixa (só o PDV)', name: 'perfil', inputValue: 'O', checked: !u.admin },
          ],
        },
        { xtype: 'izamoeda', itemId: 'meta', fieldLabel: 'Meta de vendas', value: u.meta || 0, anchor: '60%' },
        { xtype: 'component', cls: 'iza-dica', margin: '-4 0 8 115', html: 'R$ no mês, como atendente (0 = sem meta): Performance › Atendentes' },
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
      var requisicao = {
        login: v('login').trim().toLowerCase(),
        nome: v('nome').trim(),
        admin: form.down('#perfil').getValue().perfil === 'A',
        inativo: v('inativo'),
        meta: v('meta') || 0,
      }
      if (!requisicao.login || !requisicao.nome)
        return Ext.Msg.alert('Atenção', 'Informe o login e o nome.')
      if (novo) {
        if ((v('senha') || '').length < 4)
          return Ext.Msg.alert('Atenção', 'A senha precisa ter pelo menos 4 caracteres.')
        if (v('senha') !== v('confirma'))
          return Ext.Msg.alert('Atenção', 'A confirmação não confere com a senha.')
        requisicao.senha = v('senha')
      }
      form.setLoading('Gravando...')
      var chamada = novo ? Iza.api.post('/usuarios', requisicao) : Iza.api.put('/usuarios/' + u.id, requisicao)
      chamada.then(function (resposta) {
        form.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao gravar o usuário.')
        Ext.toast(novo ? 'Usuário incluído' : 'Usuário atualizado', null, 'br')
        form.destroy()
        depois && depois()
      })
    }
  }

  // ─── senha: o admin define a de alguém (u) ou cada um troca a própria (sem u: pede a atual) ───
  function senha(u) {
    var propria = !u
    var form = Ext.create('Ext.window.Window', {
      title: propria ? 'Trocar minha senha' : 'Definir senha: ' + u.login,
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 380,
      bodyPadding: 14,
      layout: 'anchor',
      defaults: { anchor: '100%', labelWidth: 120, inputType: 'password', xtype: 'textfield', enableKeyEvents: true },
      items: [
        { itemId: 'atual', fieldLabel: 'Senha atual', hidden: !propria },
        { itemId: 'nova', fieldLabel: 'Nova senha', emptyText: 'mínimo 4 caracteres' },
        { itemId: 'confirma', fieldLabel: 'Confirme' },
      ],
      buttons: [
        { text: 'Gravar', iconCls: 'iza-ico-gravar', handler: gravar },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { form.destroy() } },
      ],
      listeners: {
        afterrender: function (w) {
          w.query('textfield').forEach(function (c) { c.on('specialkey', function (_c, e) { if (e.getKey() === e.ENTER) gravar() }) })
        },
      },
    })
    form.show()
    form.down(propria ? '#atual' : '#nova').focus(false, 100)

    function gravar() {
      var v = function (id) { return form.down('#' + id).getValue() || '' }
      if (propria && !v('atual'))
        return Ext.Msg.alert('Atenção', 'Informe a senha atual.')
      if (v('nova').length < 4)
        return Ext.Msg.alert('Atenção', 'A nova senha precisa ter pelo menos 4 caracteres.')
      if (v('nova') !== v('confirma'))
        return Ext.Msg.alert('Atenção', 'A confirmação não confere com a nova senha.')
      form.setLoading('Gravando...')
      var chamada = propria ? Iza.api.patch('/usuarios/senha', { atual: v('atual'), nova: v('nova') })
        : Iza.api.patch('/usuarios/' + u.id + '/senha', { nova: v('nova') })
      chamada.then(function (resposta) {
        form.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao gravar a senha.')
        Ext.toast('Senha gravada', null, 'br')
        form.destroy()
      })
    }
  }

  Iza.desktop.registrar('configuracoes', abrir)
  return { abrir: abrir, trocarSenha: function () { senha(null) } }
})()
