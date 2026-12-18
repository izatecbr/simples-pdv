// Produtos (Simples PDV): lista e cadastro com as abas Dados, Fiscal (o que vai na NFC-e: NCM, CEST, CSOSN, CFOP,
// PIS/COFINS, EAN, IBS/CBS), Estoque e Fornecedores (os códigos vinculados pelas notas de compra). O produto importado
// da nota já chega com o fiscal da mercadoria preenchido. Unidade de compra (CX, FRD...) = produto de compra
window.Iza = window.Iza || {}

Iza.produtos = (function () {
  var aberta = null
  var TIPOS = [{ id: 'P', nome: 'Produto' }, { id: 'S', nome: 'Serviço' }]
  var ORIGENS = [
    ['0', '0 - Nacional'], ['1', '1 - Estrangeira: importação direta'], ['2', '2 - Estrangeira: mercado interno'],
    ['3', '3 - Nacional, importação 40% a 70%'], ['4', '4 - Nacional, processo produtivo básico'], ['5', '5 - Nacional, importação até 40%'],
    ['6', '6 - Estrangeira direta, sem similar'], ['7', '7 - Estrangeira interna, sem similar'], ['8', '8 - Nacional, importação acima de 70%']]
  var CSOSN = [['102', '102 - Tributada pelo Simples sem crédito'], ['103', '103 - Isenção por faixa de receita'], ['300', '300 - Imune'],
    ['400', '400 - Não tributada pelo Simples'], ['500', '500 - ICMS cobrado antes por ST']]
  var CFOP = [['5102', '5102 - Venda de mercadoria de terceiros'], ['5405', '5405 - Venda com ICMS retido por ST']]
  var PIS_COFINS = [['99', '99 - Outras operações (padrão do Simples)'], ['01', '01 - Tributável alíquota básica'], ['04', '04 - Monofásica: revenda a alíquota zero'],
    ['06', '06 - Alíquota zero'], ['07', '07 - Isenta'], ['08', '08 - Sem incidência'], ['09', '09 - Com suspensão']]
  var CCLASSTRIB = [['000001', '000001 - Tributação integral'], ['200003', '200003 - Redução de 100%'], ['200034', '200034 - Redução de 60%']]
  var ESCALA = [['', '(não informar)'], ['S', 'S - Escala relevante'], ['N', 'N - Escala não relevante']]

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var grupos = {}
    var store = Iza.api.storePaginado('/produtos',
      ['id', 'nome', 'sku', 'tipo', 'unidade', 'preco', 'desconto', 'online', 'grupo', 'subgrupo', 'inativo', 'venda', 'estoque', 'validade', 'duracao', 'intervalo'],
      function () {
        var tipo = janela.down('#tipo').getValue()
        return { localiza: janela.down('#localiza').getValue().trim(), tipo: tipo === 'T' ? null : tipo, sort: 'nome' }
      })
    store.on('load', function (s) { janela.down('#total').setText(s.getTotalCount() + ' produto(s)') })
    var buscar = function () { store.loadPage(1) }
    var selecionado = function () { return janela.down('grid').getSelection()[0] }
    var abrirForm = function (r) { formulario(r ? r.getData() : null, buscar) }

    var janela = Iza.desktop.janela({
      title: 'Produtos',
      iconCls: 'iza-ico-janela',
      width: 1000,
      height: 540,
      layout: 'border',
      items: [
        {
          region: 'north', xtype: 'form', bodyPadding: '8 10 4 10', border: false, cls: 'iza-filtro',
          layout: { type: 'hbox', align: 'middle' },
          items: [
            {
              xtype: 'textfield', itemId: 'localiza', fieldLabel: 'Nome ou SKU', labelWidth: 90, width: 420,
              listeners: { specialkey: function (_c, e) { if (e.getKey() === e.ENTER) buscar() } },
            },
            {
              xtype: 'combo', itemId: 'tipo', fieldLabel: 'Tipo', labelWidth: 40, width: 170, margin: '0 0 0 12', editable: false,
              queryMode: 'local', displayField: 'nome', valueField: 'id', value: 'T',
              store: { fields: ['id', 'nome'], data: [{ id: 'T', nome: 'Todos' }].concat(TIPOS) },
              listeners: { change: buscar },
            },
            { xtype: 'button', text: 'Buscar', iconCls: 'iza-ico-buscar', margin: '0 0 0 8', handler: buscar },
          ],
        },
        {
          region: 'center', xtype: 'grid', store: store, columnLines: true,
          tbar: [
            { text: 'Novo', iconCls: 'iza-ico-novo', handler: function () { abrirForm(null) } },
            {
              text: 'Alterar', iconCls: 'iza-ico-alterar', handler: function () {
                if (!selecionado())
                  return Ext.Msg.alert('Atenção', 'Selecione um produto na lista.')
                abrirForm(selecionado())
              },
            },
          ],
          columns: [
            { text: 'ID', dataIndex: 'id', width: 60, align: 'right' },
            { text: 'SKU', dataIndex: 'sku', width: 120, renderer: Iza.fmt.html },
            {
              text: 'Nome', dataIndex: 'nome', flex: 2, minWidth: 220,
              renderer: function (v, _m, r) { return r.get('inativo') ? '<span style="color:#999;text-decoration:line-through">' + Iza.fmt.html(v) + '</span>' : Iza.fmt.html(v) },
            },
            { text: 'Tipo', dataIndex: 'tipo', width: 70, renderer: function (t) { return t === 'S' ? 'Serviço' : t === 'L' ? 'Locação' : 'Produto' } },
            {
              text: 'Un', dataIndex: 'unidade', width: 80,
              renderer: function (u, _m, r) { var x = Iza.unidade(u); return x ? x.sigla + (r.get('venda') ? '' : ' <span style="color:#b26a00">compra</span>') : '' },
            },
            { text: 'Preço', dataIndex: 'preco', width: 90, align: 'right', renderer: Iza.fmt.real },
            {
              text: 'Estoque', dataIndex: 'estoque', width: 90, align: 'right',
              renderer: function (e) {
                if (!e || !e.ativo)
                  return '<span style="color:#999">—</span>'
                return '<span style="color:' + (e.atual < 0 ? '#c0392b' : '#222') + '">' + Iza.fmt.quantidade(e.atual) + '</span>'
              },
            },
            { text: 'Grupo', dataIndex: 'grupo', width: 150, renderer: function (g, _m, r) { return Iza.fmt.html([grupos[g], grupos[r.get('subgrupo')]].filter(Boolean).join(' › ')) } },
          ],
          listeners: { itemdblclick: function (_g, r) { abrirForm(r) } },
          bbar: { xtype: 'pagingtoolbar', store: store, items: ['->', { xtype: 'tbtext', itemId: 'total', text: '' }] },
        },
      ],
    })
    aberta = janela
    Iza.grupos.todos().then(function (lista) {
      lista.forEach(function (g) { grupos[g.id] = g.nome })
      buscar()
    })
    return janela
  }

  // ─── cadastro: Novo (produto nulo) ou Alterar. Alterar lê o produto completo (fiscal e especificação) antes ───
  function formulario(linha, depois) {
    var p = linha || {}
    var estoque = p.estoque || {}
    var detalhe = null
    var opcoes = function (lista) { return { fields: ['id', 'nome'], data: lista.map(function (x) { return { id: x[0], nome: x[1] } }) } }
    // a unidade atual entra na lista mesmo se não for do cadastro (ex.: LATA, que veio da nota)
    var unidades = Iza.UNIDADES.filter(function (u) { return u.cadastro })
    if (p.unidade && !Ext.Array.findBy(unidades, function (u) { return u.id === p.unidade }))
      unidades = unidades.concat([Iza.unidade(p.unidade)])
    // mínimo e máximo do estoque com as casas da unidade (UN inteiro, KG/L com 3)
    var casasDe = function (id) { var u = Iza.unidade(id); return u ? u.casas : 0 }

    var janela = Ext.create('Ext.window.Window', {
      title: linha ? 'Alterar Produto #' + p.id : 'Novo Produto',
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 720,
      height: 470,
      layout: 'fit',
      items: [{
        xtype: 'tabpanel', itemId: 'abas', plain: true,
        defaults: { bodyPadding: 12, layout: 'anchor', scrollable: true },
        items: [
          {
            title: 'Dados',
            defaults: { anchor: '100%', labelWidth: 110 },
            items: [
              { xtype: 'textfield', itemId: 'nome', fieldLabel: 'Nome *', value: p.nome || '', maxLength: 120, enforceMaxLength: true },
              {
                xtype: 'fieldcontainer', fieldLabel: 'Tipo', layout: 'hbox',
                items: [
                  { xtype: 'combo', itemId: 'tipo', width: 140, editable: false, queryMode: 'local', displayField: 'nome', valueField: 'id', value: p.tipo || 'P', store: { fields: ['id', 'nome'], data: TIPOS } },
                  {
                    xtype: 'combo', itemId: 'unidade', fieldLabel: 'Unidade', labelWidth: 60, margin: '0 0 0 16', width: 280, editable: false, queryMode: 'local',
                    displayField: 'nome', valueField: 'id', value: p.unidade || 'UN',
                    store: { fields: ['id', 'nome'], data: unidades.map(function (u) { return { id: u.id, nome: u.sigla + ' - ' + u.legenda + (u.venda ? '' : ' (compra)') } }) },
                    listeners: { change: function (_c, id) { if (!janela) return; janela.down('#eMinimo').setCasas(casasDe(id)); janela.down('#eMaximo').setCasas(casasDe(id)); janela.down('#eMeta').setCasas(casasDe(id)); if (!linha) janela.down('#venda').setValue(Iza.unidade(id).venda) } },
                  },
                ],
              },
              {
                xtype: 'fieldcontainer', fieldLabel: 'SKU / código', layout: 'hbox',
                items: [
                  { xtype: 'textfield', itemId: 'sku', width: 200, value: p.sku || '', maxLength: 60, enforceMaxLength: true },
                  { xtype: 'izamoeda', itemId: 'preco', fieldLabel: 'Preço venda R$', labelWidth: 100, margin: '0 0 0 16', width: 230, value: p.preco || 0 },
                ],
              },
              {
                xtype: 'fieldcontainer', fieldLabel: 'Grupo', layout: 'hbox',
                items: [
                  { xtype: 'combo', itemId: 'grupo', width: 220, editable: false, queryMode: 'local', displayField: 'nome', valueField: 'id', store: { fields: ['id', 'nome'], data: [] } },
                  { xtype: 'combo', itemId: 'subgrupo', fieldLabel: 'Subgrupo', labelWidth: 64, margin: '0 0 0 12', width: 280, editable: false, queryMode: 'local', displayField: 'nome', valueField: 'id', store: { fields: ['id', 'nome'], data: [] } },
                ],
              },
              {
                xtype: 'checkbox', itemId: 'venda', boxLabel: 'Vendido no PDV (o mínimo de estoque passa a ser por dia)',
                checked: linha ? !!p.venda : !!(Iza.unidade(p.unidade || 'UN') || {}).venda,
                // o mínimo e a meta seguem o tipo: de venda por dia (prateleira), só de compra no mês (depósito)
                listeners: { change: function (_c, v) { if (janela) { janela.down('#eMinimoRotulo').setFieldLabel(v ? 'Mínimo por dia' : 'Mínimo no mês'); janela.down('#eMetaRotulo').setFieldLabel(v ? 'Meta por dia' : 'Meta no mês') } } },
              },
              { xtype: 'checkbox', itemId: 'inativo', boxLabel: 'Inativo (some das vendas)', checked: !!p.inativo, hidden: !linha },
              { xtype: 'component', cls: 'iza-dica', html: 'Unidade de compra (CX, FRD, PCT...) já vem como só de compra: liga ao de venda pela conversão (Compras › Transferências). Se vende o fardo fechado também, marque Vendido no PDV.' },
            ],
          },
          {
            title: 'Fiscal',
            defaults: { anchor: '100%', labelWidth: 130 },
            items: [
              { xtype: 'checkbox', itemId: 'fAtivo', boxLabel: 'Emite na NFC-e (sem isso, o produto é vendido, mas fica fora da nota)' },
              {
                xtype: 'fieldcontainer', fieldLabel: 'NCM / CEST', layout: 'hbox',
                items: [
                  { xtype: 'textfield', itemId: 'fNcm', width: 140, emptyText: '8 dígitos', maxLength: 10 },
                  { xtype: 'textfield', itemId: 'fCest', fieldLabel: 'CEST', labelWidth: 40, margin: '0 0 0 12', width: 180, emptyText: '7 dígitos' },
                ],
              },
              { xtype: 'combo', itemId: 'fOrigem', fieldLabel: 'Origem', editable: false, queryMode: 'local', displayField: 'nome', valueField: 'id', store: opcoes(ORIGENS) },
              {
                xtype: 'combo', itemId: 'fCsosn', fieldLabel: 'CSOSN (venda)', queryMode: 'local', displayField: 'nome', valueField: 'id', store: opcoes(CSOSN),
                // o CFOP acompanha o CSOSN (500 = venda com ST, 5405; os demais, 5102)
                listeners: { select: function (c) { janela.down('#fCfop').setValue(c.getValue() === '500' ? '5405' : '5102') } },
              },
              { xtype: 'combo', itemId: 'fCfop', fieldLabel: 'CFOP', queryMode: 'local', displayField: 'nome', valueField: 'id', store: opcoes(CFOP) },
              {
                xtype: 'fieldcontainer', fieldLabel: 'PIS / COFINS (CST)', layout: 'hbox',
                items: [
                  { xtype: 'combo', itemId: 'fPis', width: 240, queryMode: 'local', displayField: 'nome', valueField: 'id', store: opcoes(PIS_COFINS) },
                  { xtype: 'combo', itemId: 'fCofins', margin: '0 0 0 8', width: 240, queryMode: 'local', displayField: 'nome', valueField: 'id', store: opcoes(PIS_COFINS) },
                ],
              },
              { xtype: 'textfield', itemId: 'fEan', fieldLabel: 'EAN (código de barras)', emptyText: 'Vazio = SEM GTIN' },
              { xtype: 'combo', itemId: 'fClass', fieldLabel: 'IBS/CBS (cClassTrib)', queryMode: 'local', displayField: 'nome', valueField: 'id', store: opcoes(CCLASSTRIB) },
              { xtype: 'combo', itemId: 'fEscala', fieldLabel: 'Escala', editable: false, queryMode: 'local', displayField: 'nome', valueField: 'id', store: opcoes(ESCALA) },
              { xtype: 'component', cls: 'iza-dica', itemId: 'fDica', html: 'NCM, CEST, origem, EAN e cClassTrib são da MERCADORIA (vêm da nota do fornecedor); CSOSN, CFOP e PIS/COFINS são de quem VENDE (o Simples da loja). Confira com o contador.' },
            ],
          },
          {
            title: 'Estoque',
            defaults: { anchor: '100%', labelWidth: 110 },
            items: [
              { xtype: 'checkbox', itemId: 'eAtivo', boxLabel: 'Controla estoque (a venda baixa; a compra e a transferência sobem)', checked: !!estoque.ativo },
              {
                xtype: 'fieldcontainer', itemId: 'eMinimoRotulo', layout: 'hbox',
                fieldLabel: (linha ? p.venda : (Iza.unidade(p.unidade || 'UN') || {}).venda) ? 'Mínimo por dia' : 'Mínimo no mês',
                items: [
                  { xtype: 'izaquantidade', itemId: 'eMinimo', width: 120, casas: casasDe(p.unidade || 'UN'), value: estoque.minimo || 0 },
                  { xtype: 'component', cls: 'iza-dica', margin: '4 0 0 10', html: 'para não faltar (produto de venda: por dia, na prateleira; só de compra: no mês, no depósito)' },
                ],
              },
              {
                xtype: 'fieldcontainer', fieldLabel: 'Máximo', layout: 'hbox',
                items: [
                  { xtype: 'izaquantidade', itemId: 'eMaximo', width: 120, casas: casasDe(p.unidade || 'UN'), value: estoque.maximo || 0 },
                  { xtype: 'component', cls: 'iza-dica', margin: '4 0 0 10', html: 'para não estragar' },
                ],
              },
              {
                xtype: 'fieldcontainer', itemId: 'eMetaRotulo', layout: 'hbox',
                fieldLabel: (linha ? p.venda : (Iza.unidade(p.unidade || 'UN') || {}).venda) ? 'Meta por dia' : 'Meta no mês',
                items: [
                  { xtype: 'izaquantidade', itemId: 'eMeta', width: 120, casas: casasDe(p.unidade || 'UN'), value: estoque.meta || 0 },
                  { xtype: 'component', cls: 'iza-dica', margin: '4 0 0 10', html: 'quanto se quer vender (de venda: por dia; só de compra: no mês). Acompanhe em Performance' },
                ],
              },
              {
                xtype: 'displayfield', fieldLabel: 'Saldo atual', hidden: !linha,
                value: '<b style="color:' + ((estoque.atual || 0) < 0 ? '#c0392b' : '#222') + '">' + Iza.fmt.quantidade(estoque.atual) + '</b> (muda pela venda, compra, nota de entrada e transferência)',
              },
            ],
          },
          {
            title: 'Fornecedores',
            layout: 'fit',
            bodyPadding: 0,
            disabled: !linha,
            items: [{
              xtype: 'grid', itemId: 'vinculos', columnLines: true,
              store: { fields: ['fornecedor', 'nome', 'cnpj', 'codigo', 'unidade'], data: [] },
              columns: [
                { text: 'Fornecedor', dataIndex: 'nome', flex: 2, renderer: Iza.fmt.html },
                { text: 'CNPJ', dataIndex: 'cnpj', width: 150, renderer: function (v) { return Iza.fmt.cpfCnpj(v) } },
                { text: 'Código no fornecedor', dataIndex: 'codigo', width: 150, renderer: Iza.fmt.html },
                { text: 'Un na nota', dataIndex: 'unidade', width: 90 },
              ],
              viewConfig: { emptyText: '<div style="padding:12px;color:#888">Nenhum vínculo: os códigos chegam pela importação da nota de compra.</div>', deferEmptyText: false },
            }],
          },
        ],
      }],
      buttons: [
        { text: 'Gravar', iconCls: 'iza-ico-gravar', handler: gravar },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })
    janela.show()
    var campo = function (id) { return janela.down('#' + id) }
    campo('nome').focus(false, 100)

    // grupos e subgrupos (o subgrupo só os do grupo escolhido)
    var todosGrupos = []
    function filtrarSubgrupos(manter) {
      var g = campo('grupo').getValue()
      var subs = todosGrupos.filter(function (x) { return x.pai && x.pai === g && (!x.inativo || x.id === p.subgrupo) })
      campo('subgrupo').getStore().loadData([{ id: 0, nome: 'Sem subgrupo' }].concat(subs.map(function (x) { return { id: x.id, nome: x.nome } })))
      campo('subgrupo').setValue(manter && p.subgrupo ? p.subgrupo : 0)
    }
    Iza.grupos.todos().then(function (lista) {
      todosGrupos = lista
      var gs = lista.filter(function (x) { return !x.pai && (!x.inativo || x.id === p.grupo) })
      campo('grupo').getStore().loadData([{ id: 0, nome: 'Sem grupo' }].concat(gs.map(function (x) { return { id: x.id, nome: x.nome } })))
      campo('grupo').setValue(p.grupo || 0)
      filtrarSubgrupos(true)
      campo('grupo').on('change', function () { filtrarSubgrupos(false) })
    })

    // alteração: o produto completo (fiscal e especificação) e os fornecedores vinculados
    if (linha) {
      janela.setLoading('Carregando...')
      Promise.all([Iza.api.get('/produtos/' + p.id), Iza.api.get('/produtos/' + p.id + '/fornecedores')]).then(function (r) {
        janela.setLoading(false)
        if (!r[0].success)
          return Iza.api.falha(r[0], 'Erro ao carregar o produto.')
        detalhe = r[0].body || {}
        var f = {}
        try {
          f = typeof detalhe.fiscal === 'string' ? JSON.parse(detalhe.fiscal) : (detalhe.fiscal || {})
        }
        catch (e) { f = {} }
        preencherFiscal(f || {})
        if (r[1].success)
          campo('vinculos').getStore().loadData(r[1].body || [])
      })
    }
    else {
      preencherFiscal({})
    }

    function preencherFiscal(f) {
      campo('fAtivo').setValue(!!f.ativo)
      campo('fNcm').setValue(f.ncm || '')
      campo('fCest').setValue(f.cest || '')
      campo('fOrigem').setValue(f.origem || '0')
      campo('fCsosn').setValue(f.csosn || '102')
      campo('fCfop').setValue(f.cfop || (f.csosn === '500' ? '5405' : '5102'))
      campo('fPis').setValue(f.pisCst || '99')
      campo('fCofins').setValue(f.cofinsCst || '99')
      campo('fEan').setValue(f.ean || '')
      campo('fClass').setValue(f.cclasstrib || '000001')
      campo('fEscala').setValue(f.indEscala || '')
    }

    function gravar() {
      var nome = campo('nome').getValue().trim()
      if (!nome)
        return Ext.Msg.alert('Atenção', 'Informe o nome.')
      var tipo = campo('tipo').getValue()
      var unidade = Iza.unidade(campo('unidade').getValue())
      if (tipo !== 'P' && unidade && !unidade.venda)
        return Ext.Msg.alert('Atenção', 'Unidade de compra (' + unidade.sigla + ') só para produto.')
      var fiscalAtivo = campo('fAtivo').getValue()
      var ncm = Iza.fmt.digitos(campo('fNcm').getValue())
      if (tipo === 'P' && fiscalAtivo && ncm.length !== 8) {
        campo('abas').setActiveTab(1)
        return Ext.Msg.alert('Atenção', 'Informe o NCM (8 dígitos) para emitir na NFC-e.')
      }
      var grupo = campo('grupo').getValue()
      var subgrupo = campo('subgrupo').getValue()
      var requisicao = {
        nome: nome,
        tipo: tipo,
        unidade: campo('unidade').getValue(),
        sku: campo('sku').getValue().trim().toUpperCase() || null,
        preco: campo('preco').getValue() || 0,
        grupo: grupo || null,
        subgrupo: grupo && subgrupo ? subgrupo : null,
        inativo: campo('inativo').getValue(),
        venda: campo('venda').getValue(),
        validade: linha ? (p.validade || null) : null,
        estoque: tipo === 'P'
          ? { ativo: campo('eAtivo').getValue(), minimo: campo('eMinimo').getValue() || 0, maximo: campo('eMaximo').getValue() || 0, meta: campo('eMeta').getValue() || 0 }
          : { ativo: false, minimo: 0, maximo: 0 },
        // o que esta tela não mexe vai como estava (nulo = a API mantém)
        especificacao: detalhe ? (detalhe.especificacao || null) : null,
        composicao: null,
        fiscal: tipo !== 'P' ? null : {
          ativo: fiscalAtivo,
          ncm: ncm || null,
          cest: Iza.fmt.digitos(campo('fCest').getValue()) || null,
          indEscala: campo('fEscala').getValue() || null,
          origem: campo('fOrigem').getValue() || '0',
          csosn: campo('fCsosn').getValue() || '102',
          cfop: campo('fCfop').getValue() || '5102',
          pisCst: campo('fPis').getValue() || '99',
          cofinsCst: campo('fCofins').getValue() || '99',
          ean: Iza.fmt.digitos(campo('fEan').getValue()) || null,
          cclasstrib: campo('fClass').getValue() || '000001',
        },
      }
      janela.setLoading('Gravando...')
      var chamada = linha ? Iza.api.put('/produtos/' + p.id, requisicao) : Iza.api.post('/produtos', requisicao)
      chamada.then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao gravar o produto.')
        Ext.toast(linha ? 'Produto atualizado' : 'Produto incluído', null, 'br')
        janela.destroy()
        depois && depois()
      })
    }
  }

  Iza.desktop.registrar('produtos', abrir)
  return { abrir: abrir }
})()
