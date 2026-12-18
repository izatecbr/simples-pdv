// Financeiro › Movimentações (Simples PDV): o movimento diário / caixa no intervalo de datas (padrão: hoje).
// À esquerda as operações do período (pelo dia da operação, sem as canceladas); à direita os pagamentos compensados
// (pelo dia em que foram pagos), entradas e saídas juntas. Embaixo, o caixa por meio: entrou, saiu e o saldo.
// Na janela (administrador), Receber e Pagar lançam no caixa na hora (Receita e Despesa já baixadas); a Consulta do
// PDV usa o mesmo painel sem esses botões. Venda com NFC-e autorizada: o ícone 🧾 abre o cupom e reimprime
window.Iza = window.Iza || {}

Iza.movimentacoes = (function () {
  var aberta = null
  var iso = function (d) { return d ? Ext.Date.format(d, 'Y-m-d') : null }
  // nas listas, data do ano atual sem o ano (03/12); de outro ano, completa (28/12/2025)
  var dataCurta = function (d) {
    if (!d) return ''
    return String(d).indexOf(String(new Date().getFullYear())) === 0 ? d.slice(8, 10) + '/' + d.slice(5, 7) : Iza.fmt.data(d)
  }
  // a API manda só a sigla do meio (MeioPagamento): a legenda fica aqui
  var MEIOS = { R: 'Dinheiro', P: 'Pix', I: 'Pix (C6 Pay)', C: 'Crédito', D: 'Débito', B: 'Boleto', Z: 'Prazo' }
  var meioNome = function (m) { if (!m) return ''; var id = m.id || m; return m.legenda || MEIOS[id] || id }
  var meioId = function (m) { return m ? (m.id || m) : '' }
  // descrição: o título da operação (sem título: o tipo) e a pessoa; o localizador tem coluna própria
  var TIPOS = { V: 'Venda', S: 'Serviço', L: 'Locação', P: 'Parcela', R: 'Receita', A: 'Compra', D: 'Despesa', Q: 'Dívida', T: 'Proposta', B: 'Brinde', E: 'Entrada' }
  var descricao = function (t, meta, r) {
    var tipo = r.get('tipo')
    if (t)
      meta.tdAttr = 'data-qtip="' + Ext.String.htmlEncode(Iza.fmt.html(t)) + '"'
    return '<b>' + Iza.fmt.html(t || TIPOS[tipo] || tipo || '') + '</b>'
      + (r.get('nome') ? ' <span style="color:#777">· ' + Iza.fmt.html(r.get('nome')) + '</span>' : '')
  }
  // R entra (azul), D sai (vermelho, negativo); I não mexe no caixa (cinza)
  var valor = function (v, movimento) {
    if (movimento === 'D')
      return '<span style="color:#b3261e">- ' + Iza.fmt.real(v) + '</span>'
    if (movimento === 'I')
      return '<span style="color:#999">' + Iza.fmt.real(v) + '</span>'
    return '<span style="color:#1d4f85">' + Iza.fmt.real(v) + '</span>'
  }

  // o painel (filtro, operações, pagamentos e o caixa): a janela de Movimentações e a aba Consulta do PDV.
  // painel.carregar() recarrega com o período do filtro. config.lancamentos = true: os botões Receber e Pagar
  function painel(config) {
    config = Ext.apply({}, config)
    var lancamentos = !!config.lancamentos
    delete config.lancamentos
    var periodo = function () { return { de: iso(alvo.down('#de').getValue()), ate: iso(alvo.down('#ate').getValue()) } }
    var operacoes = Iza.api.storePaginado('/movimentacoes',
      ['id', 'localizador', 'data', 'titulo', 'nome', 'valor', 'tipo', 'movimento', 'restante', 'fiscalTipo', 'fiscalNumero', 'fiscalAutorizada'], periodo, 50)
    var pagamentos = Iza.api.storePaginado('/pagamentos',
      ['id', 'operacao', 'tipo', 'movimento', 'meio', 'nome', 'titulo', 'documento', 'compensacao', 'valor', 'localizador'],
      function () { return Ext.apply({ previsto: false, todos: true }, periodo()) }, 50)

    function carregar() {
      var p = periodo()
      if (!p.de || !p.ate)
        return Ext.Msg.alert('Atenção', 'Informe o período.')
      if (p.de > p.ate)
        return Ext.Msg.alert('Atenção', 'A data inicial é depois da final.')
      operacoes.loadPage(1)
      pagamentos.loadPage(1)
      caixa(p)
    }

    // o caixa do período por meio: as duas somas da API (entradas R e saídas D), compensados
    function caixa(p) {
      var filtro = function (movimento) { return Ext.apply({ movimento: movimento, previsto: false }, p) }
      Promise.all([Iza.api.get('/pagamentos/totais', filtro('R')), Iza.api.get('/pagamentos/totais', filtro('D'))]).then(function (r) {
        var linhas = {}
        var somar = function (resposta, campo) {
          ;(resposta.success ? resposta.body || [] : []).forEach(function (t) {
            var id = meioId(t.meio)
            linhas[id] = linhas[id] || { meio: meioNome(t.meio), entrou: 0, saiu: 0 }
            linhas[id][campo] += t.valor || 0
          })
        }
        somar(r[0], 'entrou')
        somar(r[1], 'saiu')
        var entrou = 0, saiu = 0
        var html = '<table class="iza-caixa"><tr><th>Meio</th><th>Entrou</th><th>Saiu</th><th>Saldo</th></tr>'
        Ext.Object.each(linhas, function (_id, l) {
          entrou += l.entrou
          saiu += l.saiu
          html += '<tr><td>' + Iza.fmt.html(l.meio) + '</td><td>' + Iza.fmt.real(l.entrou) + '</td><td>' + Iza.fmt.real(l.saiu)
            + '</td><td><b>' + Iza.fmt.real(l.entrou - l.saiu) + '</b></td></tr>'
        })
        html += '<tr class="iza-caixa-total"><td>Total</td><td>' + Iza.fmt.real(entrou) + '</td><td>' + Iza.fmt.real(saiu)
          + '</td><td><b>' + Iza.fmt.real(entrou - saiu) + '</b></td></tr></table>'
        if (!Object.keys(linhas).length)
          html = '<div class="iza-dica" style="padding:6px">Nenhum pagamento compensado no período.</div>'
        alvo.down('#caixa').setHtml(html)
      })
    }

    var hoje = new Date()
    var alvo = Ext.create('Ext.panel.Panel', Ext.apply({
      border: false,
      layout: { type: 'hbox', align: 'stretch' },
      tbar: {
        cls: 'iza-filtro',
        items: [
          { xtype: 'datefield', itemId: 'de', fieldLabel: 'De', labelWidth: 22, width: 140, format: 'd/m/Y', value: hoje },
          { xtype: 'datefield', itemId: 'ate', fieldLabel: 'Até', labelWidth: 26, width: 144, format: 'd/m/Y', value: hoje },
          { text: 'Atualizar', iconCls: 'iza-ico-buscar', handler: function () { carregar() } },
          '-',
          { text: 'Hoje', handler: function () { alvo.down('#de').setValue(new Date()); alvo.down('#ate').setValue(new Date()); carregar() } },
          {
            text: 'Este mês', handler: function () {
              var d = new Date()
              alvo.down('#de').setValue(Ext.Date.getFirstDateOfMonth(d))
              alvo.down('#ate').setValue(Ext.Date.getLastDateOfMonth(d))
              carregar()
            },
          },
        ].concat(lancamentos ? [
          '->',
          { text: 'Receber', iconCls: 'iza-ico-receber', tooltip: 'Lança uma entrada no caixa, já recebida (ex.: troco inicial)', handler: function () { lancar('R', carregar) } },
          { text: 'Pagar', iconCls: 'iza-ico-pagar', tooltip: 'Lança uma saída do caixa, já paga (ex.: conta de luz, sangria)', handler: function () { lancar('D', carregar) } },
        ] : []),
      },
      items: [
        {
          xtype: 'grid', title: 'Operações', flex: 1, store: operacoes, columnLines: true, margin: '0 4 0 0',
          columns: [
            { text: 'Data', dataIndex: 'data', width: 70, renderer: dataCurta },
            { text: 'Localizador', dataIndex: 'localizador', width: 95, renderer: function (v, _m, r) { return Iza.fmt.html(v || ('#' + r.get('id'))) } },
            {
              text: 'Descrição', dataIndex: 'titulo', flex: 1,
              renderer: descricao,
            },
            {
              // NFC-e autorizada: o ícone abre o cupom (com Reimprimir)
              xtype: 'actioncolumn', text: 'NF', width: 42, align: 'center', menuDisabled: true, sortable: false,
              items: [{
                getClass: function (_v, meta, r) {
                  if (!r.get('fiscalAutorizada')) return 'x-hidden'
                  meta.tdAttr = 'data-qtip="NFC-e nº ' + (r.get('fiscalNumero') || '') + ': ver e reimprimir"'
                  return 'iza-ico-nfce'
                },
                handler: function (_g, _l, _c, _i, _e, r) { if (r.get('fiscalAutorizada')) Iza.danfce.ver(r.get('id'), r.get('fiscalNumero')) },
              }],
            },
            {
              text: 'Valor', dataIndex: 'valor', width: 130, align: 'right',
              // pendente (restante em aberto) logo abaixo do valor: "a receber" na receita, "a pagar" na despesa
              renderer: function (v, _m, r) {
                var m = r.get('movimento')
                var aberto = m !== 'I' && r.get('restante') > 0
                return valor(v, m) + (aberto ? '<br><span style="color:#c2410c;font-size:11px">' + (m === 'D' ? 'a pagar' : 'a receber') + ' ' + Iza.fmt.real(r.get('restante')) + '</span>' : '')
              },
            },
          ],
          bbar: { xtype: 'pagingtoolbar', store: operacoes },
        },
        {
          xtype: 'container', flex: 1, margin: '0 0 0 4', layout: { type: 'vbox', align: 'stretch' },
          items: [
            {
              xtype: 'grid', title: 'Pagamentos (compensados)', flex: 1, store: pagamentos, columnLines: true,
              columns: [
                { text: 'Data', dataIndex: 'compensacao', width: 70, renderer: dataCurta },
                { text: 'Localizador', dataIndex: 'localizador', width: 95, renderer: function (v, _m, r) { return Iza.fmt.html(v || ('#' + r.get('operacao'))) } },
                {
                  text: 'Descrição', dataIndex: 'titulo', flex: 1,
                  renderer: descricao,
                },
                { text: 'Meio', dataIndex: 'meio', width: 90, renderer: function (m) { return Iza.fmt.html(meioNome(m)) } },
                { text: 'Valor', dataIndex: 'valor', width: 110, align: 'right', renderer: function (v, _m, r) { return valor(v, r.get('movimento')) } },
              ],
              bbar: { xtype: 'pagingtoolbar', store: pagamentos },
            },
            { xtype: 'panel', title: 'Caixa do período', itemId: 'caixa', margin: '6 0 0 0', bodyPadding: 6, html: '' },
          ],
        },
      ],
    }, config))
    alvo.carregar = carregar
    alvo.on('afterrender', function () { carregar() }, null, { single: true })
    return alvo
  }

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    aberta = Iza.desktop.janela({
      title: 'Movimentações',
      iconCls: 'iza-ico-janela',
      width: 1100,
      height: 600,
      layout: 'fit',
      items: [painel({ lancamentos: true })],
    })
    return aberta
  }

  // ─── Receber (R) ou Pagar (D): lança no caixa já baixado hoje; confere antes (lançado não se altera) ───
  var MEIOS_LANCAMENTO = [['R', 'Dinheiro'], ['P', 'Pix'], ['C', 'Crédito'], ['D', 'Débito']]
  function lancar(tipo, depois) {
    var receita = tipo === 'R'
    var pessoas = Iza.api.storePaginado(receita ? '/clientes' : '/fornecedores', ['id', 'nome'], null, 20)
    var janela = Ext.create('Ext.window.Window', {
      title: receita ? 'Receber: entrada no caixa' : 'Pagar: saída do caixa',
      iconCls: receita ? 'iza-ico-receber' : 'iza-ico-pagar',
      modal: true,
      width: 480,
      bodyPadding: 12,
      layout: 'anchor',
      defaults: { anchor: '100%', labelWidth: 90 },
      items: [
        { xtype: 'textfield', itemId: 'descricao', fieldLabel: 'Descrição *', maxLength: 80, enforceMaxLength: true,
          emptyText: receita ? 'Ex.: troco inicial, venda avulsa' : 'Ex.: conta de luz, sangria, frete' },
        { xtype: 'izamoeda', itemId: 'valor', fieldLabel: 'Valor R$ *', anchor: null, width: 230, value: 0 },
        {
          xtype: 'fieldcontainer', fieldLabel: 'Meio',
          items: [{
            xtype: 'segmentedbutton', itemId: 'meio', allowDepress: false,
            items: MEIOS_LANCAMENTO.map(function (m, i) { return { text: m[1], value: m[0], pressed: i === 0 } }),
          }],
        },
        {
          xtype: 'combo', itemId: 'pessoa', fieldLabel: receita ? 'Cliente' : 'Fornecedor', store: pessoas, displayField: 'nome', valueField: 'id',
          queryParam: 'localiza', queryMode: 'remote', minChars: 2, forceSelection: true, emptyText: 'Opcional', triggerAction: 'query',
        },
        { xtype: 'textfield', itemId: 'observacao', fieldLabel: 'Observação', maxLength: 250, enforceMaxLength: true, emptyText: 'Opcional' },
        { xtype: 'component', cls: 'iza-dica', margin: '4 0 0 95', html: 'Entra no caixa de hoje, já ' + (receita ? 'recebido' : 'pago') + '.' },
      ],
      buttons: [
        { text: receita ? 'Receber' : 'Pagar', iconCls: 'iza-ico-gravar', handler: gravar },
        { text: 'Cancelar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })
    janela.show()
    janela.down('#descricao').focus(false, 100)

    function gravar() {
      var descricao = janela.down('#descricao').getValue().trim()
      var valor = janela.down('#valor').getValue()
      var meio = janela.down('#meio').getValue()
      var pessoa = janela.down('#pessoa').getValue()
      if (!descricao)
        return Ext.Msg.alert('Atenção', 'Informe a descrição.')
      if (!(valor > 0))
        return Ext.Msg.alert('Atenção', 'Informe o valor.')
      var nomeMeio = Ext.Array.findBy(MEIOS_LANCAMENTO, function (m) { return m[0] === meio })[1]
      Ext.Msg.confirm(receita ? 'Confirmar recebimento' : 'Confirmar pagamento',
        (receita ? 'Entra' : 'Sai') + ' <b>R$ ' + Iza.fmt.real(valor) + '</b> em <b>' + nomeMeio + '</b>, hoje:<br>' + Iza.fmt.html(descricao)
        + '<br><br>Depois de lançado, não pode ser alterado. Confere?', function (b) {
        if (b !== 'yes')
          return
        janela.setLoading('Lançando...')
        Iza.api.post(receita ? '/lancamentos/receitas' : '/lancamentos/despesas', {
          descricao: descricao, valor: valor, meio: meio, nominal: pessoa ? { id: pessoa } : null,
          observacao: janela.down('#observacao').getValue().trim() || null,
        }).then(function (resposta) {
          janela.setLoading(false)
          if (!resposta.success)
            return Iza.api.falha(resposta, 'Erro ao lançar.')
          Ext.toast((receita ? 'Recebimento' : 'Pagamento') + ' lançado', null, 'br')
          janela.destroy()
          depois && depois()
        })
      })
    }
  }

  Iza.desktop.registrar('movimentacoes', abrir)
  return { abrir: abrir, painel: painel }
})()
