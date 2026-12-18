// Vendas › PDV (Simples PDV): o caixa de balcão, todo no teclado. Bipa/digita o SKU (ou "5x SKU", "0,5x SKU") e Enter;
// vários resultados abrem a escolha. O pagamento é por botão (sem digitar valor): a forma escolhida paga o total.
//   F2 Pix · F3 Dinheiro · F4 Débito · F6 Outros · F7 altera a quantidade · Del remove o item · F9 Concluir · Esc limpa a venda
// Concluída: F8 emite a NFC-e (CPF opcional) e, autorizada, imprime o cupom sozinho; depois o F8 reimprime. Enter/Esc abre a próxima venda. Não abre maximizada: fica centralizada.
// O preço vem do cadastro (com a promoção), o mesmo cálculo da API; cliente = Balcão
// Atendente: começa no usuário logado; trocado (o pessoal do balcão), vale para as próximas vendas até trocar de novo
window.Iza = window.Iza || {}

Iza.pdv = (function () {
  var aberta = null
  var PADRAO = /^(\d+(?:[.,]\d+)?)\s*[x*]\s*(.+)$/i
  var MEIOS = {
    P: { tecla: 'F2', nome: 'Pix' },
    R: { tecla: 'F3', nome: 'Dinheiro' },
    D: { tecla: 'F4', nome: 'Débito' },
  }
  var arredondar = function (v, casas) { var f = Math.pow(10, casas); return Math.round((v || 0) * f) / f }
  var precoFinal = function (p) { return arredondar((p.preco || 0) * (1 - (p.desconto || 0) / 100), 2) }
  var sigla = function (u) { var x = Iza.unidade(u && u.id ? u.id : u); return x ? x.sigla : '' }

  function abrir(opcoes) {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var itens = Ext.create('Ext.data.Store', { fields: ['produto', 'sku', 'nome', 'unidade', 'preco', 'quantidade', 'total'] })
    var sessao = Iza.sessao.atual()
    var logado = sessao && sessao.usuario ? sessao.usuario : {}
    // quem pode atender: os usuários ativos da loja (começa só com o logado, até a API responder)
    var atendentes = Ext.create('Ext.data.Store', { fields: ['id', 'nome'], data: logado.id ? [{ id: logado.id, nome: logado.nome }] : [] })
    Iza.api.get('/usuarios/atendentes').then(function (resposta) {
      if (resposta.success && resposta.body && resposta.body.length)
        atendentes.loadData(resposta.body)
    })
    // a venda em andamento: forma escolhida e, depois de concluir, o retorno da API
    var estado = { meio: null, concluida: null, ocupado: false }

    var total = function () { var t = 0; itens.each(function (r) { t += r.get('total') }); return arredondar(t, 2) }

    function atualizar() {
      var t = total()
      var c = estado.concluida
      janela.down('#total').setHtml('<div class="iza-pdv-rotulo">TOTAL</div><div class="iza-pdv-valor">R$ ' + Iza.fmt.real(t) + '</div>'
        + '<div class="iza-pdv-sub">' + itens.getCount() + ' item(ns)</div>')
      Ext.Object.each(MEIOS, function (id) {
        var b = janela.down('#meio' + id)
        b.setPressed(estado.meio === id)
        b.setDisabled(!!c || !itens.getCount())
      })
      janela.down('#outros').setDisabled(!!c || !itens.getCount())
      janela.down('#concluir').setDisabled(!!c || !itens.getCount() || !estado.meio)
      janela.down('#nfce').setVisible(!!c)
      // autorizada: o F8 passa a imprimir (de novo) o cupom
      janela.down('#nfce').setText(c && c.documento ? '<b>F8</b> &nbsp;Imprimir NFC-e' : '<b>F8</b> &nbsp;Emitir NFC-e')
      janela.down('#nova').setVisible(!!c)
      janela.down('#entrada').setDisabled(!!c)
      janela.down('#atendente').setDisabled(!!c)
      var situacao = janela.down('#situacao')
      if (c)
        situacao.setHtml('<div class="iza-pdv-ok">Venda <b>' + Iza.fmt.html(c.localizador || ('#' + c.id)) + '</b> concluída</div>'
          + '<div class="iza-pdv-sub">' + Iza.fmt.html(MEIOS[estado.meio].nome) + ' · R$ ' + Iza.fmt.real(c.total) + '</div>'
          + (c.atendente ? '<div class="iza-pdv-sub">Atendente: ' + Iza.fmt.html(c.atendente) + '</div>' : '')
          + (c.nota ? '<div class="iza-pdv-sub">' + c.nota + '</div>' : '')
          + '<div class="iza-pdv-sub">F8 ' + (c.documento ? 'imprimir NFC-e' : 'NFC-e') + ' · Enter próxima venda</div>')
      else if (estado.meio)
        situacao.setHtml('<div class="iza-pdv-sub">Pagamento</div><div class="iza-pdv-meio">' + MEIOS[estado.meio].nome + '</div>'
          + '<div class="iza-pdv-sub">F9 para concluir</div>')
      else
        situacao.setHtml(itens.getCount() ? '<div class="iza-pdv-sub">Escolha a forma de pagamento (F2, F3, F4)</div>' : '<div class="iza-pdv-sub">Bipe ou digite o produto</div>')
    }

    function focar() {
      if (!estado.concluida && (!naVenda || naVenda()))
        janela.down('#entrada').focus(false, 50)
    }

    function adicionar(p, quantidade) {
      var linha = itens.findRecord('produto', p.id, 0, false, false, true)
      var preco = precoFinal(p)
      if (linha) {
        var q = arredondar(linha.get('quantidade') + quantidade, 3)
        linha.set({ quantidade: q, total: arredondar(preco * q, 2) })
      }
      else {
        linha = itens.add({ produto: p.id, sku: p.sku, nome: p.nome, unidade: p.unidade, preco: preco, quantidade: quantidade, total: arredondar(preco * quantidade, 2) })[0]
      }
      janela.down('#itens').getSelectionModel().select(linha)
      atualizar()
    }

    // Enter na entrada: SKU exato (ou um só resultado) entra direto; vários abrem a escolha
    function lerEntrada() {
      var campo = janela.down('#entrada')
      var texto = (campo.getValue() || '').trim()
      if (!texto || estado.ocupado)
        return
      var partes = PADRAO.exec(texto)
      var quantidade = partes ? Number(partes[1].replace(',', '.')) : 1
      var termo = (partes ? partes[2] : texto).trim()
      if (!(quantidade > 0))
        return Ext.toast('Quantidade inválida', null, 'br')
      estado.ocupado = true
      Iza.api.get('/produtos', { localiza: termo, tipo: 'P', size: 10 }).then(function (resposta) {
        estado.ocupado = false
        if (!resposta.success && resposta.status.code !== 204)
          return Iza.api.falha(resposta, 'Erro ao buscar o produto.')
        var lista = (resposta.body || []).filter(function (p) { return !p.inativo })
        var exato = lista.filter(function (p) { return (p.sku || '').toUpperCase() === termo.toUpperCase() })[0] || (lista.length === 1 ? lista[0] : null)
        if (exato) {
          adicionar(exato, quantidade)
          campo.setValue('')
          return focar()
        }
        if (!lista.length) {
          Ext.toast('Produto não encontrado: ' + Iza.fmt.html(termo), null, 'br')
          return campo.focus(true, 50)
        }
        escolher(lista, function (p) {
          adicionar(p, quantidade)
          campo.setValue('')
          focar()
        })
      })
    }

    function pagar(meio) {
      if (estado.concluida || !itens.getCount())
        return
      estado.meio = meio
      atualizar()
    }

    function concluir() {
      if (estado.concluida || estado.ocupado || !itens.getCount())
        return
      if (!estado.meio)
        return Ext.toast('Escolha a forma de pagamento (F2 Pix, F3 Dinheiro, F4 Débito)', null, 'br')
      var t = total()
      var lista = []
      itens.each(function (r) { lista.push({ produto: r.get('produto'), quantidade: r.get('quantidade') }) })
      estado.ocupado = true
      janela.setLoading('Concluindo...')
      var campoAtendente = janela.down('#atendente')
      var atendente = campoAtendente.getValue() || null
      Iza.api.post('/vendas', { nominal: null, itens: lista, pagamentos: [{ meio: estado.meio, valor: t }], atendente: atendente }).then(function (resposta) {
        estado.ocupado = false
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao concluir a venda.')
        estado.concluida = resposta.body || {}
        estado.concluida.atendente = campoAtendente.getRawValue()
        atualizar()
        janela.down('#nova').focus(false, 50)
      })
    }

    function nova() {
      itens.removeAll()
      estado.meio = null
      estado.concluida = null
      janela.down('#entrada').setValue('')
      atualizar()
      focar()
    }

    function limpar() {
      if (estado.concluida)
        return nova()
      if (!itens.getCount())
        return focar()
      Ext.Msg.confirm('Limpar', 'Descartar os itens desta venda?', function (b) {
        if (b === 'yes')
          nova()
        else
          focar()
      })
    }

    // Del (remover) e F7 (alterar a quantidade): o modal pergunta o número do item (já vem o selecionado, ou o último
    // bipado) e mostra qual é. No F7 vem também a nova quantidade: Enter no nº passa para ela; quantidade 0 remove
    function editarItem(alterar) {
      if (estado.concluida || !itens.getCount())
        return
      var grid = janela.down('#itens')
      var selecionado = grid.getSelection()[0]
      var inicial = selecionado ? itens.indexOf(selecionado) + 1 : itens.getCount()
      var linha = function (n) { return itens.getAt((n || 0) - 1) }
      var descrever = function (n) {
        var r = linha(n)
        return r ? '<b>' + Iza.fmt.html(r.get('nome')) + '</b><br>' + Iza.fmt.quantidade(r.get('quantidade')) + ' ' + sigla(r.get('unidade'))
          + ' · R$ ' + Iza.fmt.real(r.get('preco')) + ' cada · total R$ ' + Iza.fmt.real(r.get('total'))
          : '<span style="color:#b3261e">Não existe o item ' + (n || '') + '</span>'
      }
      var modal = Ext.create('Ext.window.Window', {
        title: alterar ? 'Alterar quantidade' : 'Remover item',
        modal: true,
        width: 400,
        bodyPadding: 12,
        layout: 'anchor',
        items: [
          {
            xtype: 'numberfield', itemId: 'numero', fieldLabel: 'Item nº', labelWidth: 80, width: 180, minValue: 1, maxValue: itens.getCount(),
            allowDecimals: false, hideTrigger: true, value: inicial,
            listeners: {
              change: function (_c, n) {
                modal.down('#qual').setHtml(descrever(n))
                var r = linha(n)
                if (alterar && r)
                  modal.down('#quantidade').setValue(r.get('quantidade'))
              },
              specialkey: function (_c, e) {
                if (e.getKey() !== e.ENTER)
                  return
                if (alterar && linha(modal.down('#numero').getValue()))
                  modal.down('#quantidade').focus(true, 50)
                else
                  confirmar()
              },
            },
          },
          { xtype: 'component', itemId: 'qual', margin: '8 0', style: 'font-size:14px', html: descrever(inicial) },
          {
            xtype: 'numberfield', itemId: 'quantidade', fieldLabel: 'Nova quantidade', labelWidth: 110, width: 230, hidden: !alterar,
            minValue: 0, decimalPrecision: 3, hideTrigger: true, value: linha(inicial) ? linha(inicial).get('quantidade') : null,
            listeners: { specialkey: function (_c, e) { if (e.getKey() === e.ENTER) confirmar() } },
          },
          { xtype: 'component', hidden: !alterar, cls: 'iza-dica', html: 'Quantidade 0 remove o item.' },
        ],
        buttons: [
          { text: alterar ? 'Gravar (Enter)' : 'Remover (Enter)', iconCls: 'iza-ico-gravar', handler: function () { confirmar() } },
          { text: 'Cancelar (Esc)', iconCls: 'iza-ico-cancelar', handler: function () { modal.destroy() } },
        ],
        listeners: { destroy: function () { focar() } },
      })
      function confirmar() {
        var r = linha(modal.down('#numero').getValue())
        if (!r)
          return modal.down('#numero').focus(true, 50)
        var quantidade = alterar ? arredondar(modal.down('#quantidade').getValue(), 3) : 0
        if (alterar && !(quantidade >= 0))
          return modal.down('#quantidade').focus(true, 50)
        if (quantidade > 0) {
          r.set({ quantidade: quantidade, total: arredondar(r.get('preco') * quantidade, 2) })
          grid.getSelectionModel().select(r)
        }
        else {
          itens.remove(r)
          // a seleção passa para o último item
          if (itens.getCount())
            grid.getSelectionModel().select(itens.last())
          else
            estado.meio = null
        }
        atualizar()
        modal.destroy()
      }
      modal.show()
      // F7: o foco vai direto na quantidade do item sugerido (Shift+Tab volta para o nº e troca o item)
      modal.down(alterar ? '#quantidade' : '#numero').focus(true, 100)
    }

    // NFC-e da venda concluída (F8): CPF/CNPJ opcional; a API (pelo izapay-nfe) emite e devolve o número e a situação.
    // Autorizada: imprime o cupom (DANFCE) na hora; já autorizada, o F8 só imprime de novo
    function nfce() {
      var c = estado.concluida
      if (!c)
        return
      if (c.documento)
        return Iza.danfce.imprimir(c.id)
      Ext.Msg.prompt('NFC-e', 'CPF ou CNPJ na nota (opcional):', function (b, texto) {
        if (b !== 'ok')
          return
        var documento = Iza.fmt.digitos(texto || '')
        janela.setLoading('Emitindo a NFC-e...')
        Iza.api.post('/operacoes/' + c.id + '/nfce', documento ? { cpfCnpj: documento } : {}).then(function (resposta) {
          janela.setLoading(false)
          if (!resposta.success)
            return Iza.api.falha(resposta, 'Erro ao emitir a NFC-e.')
          var n = resposta.body || {}
          c.nota = 'NFC-e ' + (n.numero || '') + ' · ' + Iza.fmt.html(n.statusLegenda || n.status || '') + (n.motivo && n.status !== 'AU' ? ' · ' + Iza.fmt.html(n.motivo) : '')
          if (n.status === 'AU') {
            c.documento = n.id
            Iza.danfce.imprimir(c.id)
          }
          atualizar()
          janela.down('#nova').focus(false, 50)
        })
      })
    }

    var botaoMeio = function (id) {
      return {
        xtype: 'button', itemId: 'meio' + id, scale: 'large', enableToggle: true, allowDepress: false, cls: 'iza-pdv-botao',
        text: '<b>' + MEIOS[id].tecla + '</b> &nbsp;' + MEIOS[id].nome, handler: function () { pagar(id); focar() },
      }
    }

    // fixo (operador, sem menu): a janela não fecha nem minimiza
    var fixo = !!(opcoes && opcoes.fixo)
    var janela = Iza.desktop.janela({
      title: 'PDV · Venda de balcão',
      iconCls: 'iza-ico-janela',
      // sempre maximizado; operador: fixo (sem restaurar, fechar ou minimizar); admin (pelo menu): pode restaurar
      maximized: true,
      maximizable: !fixo,
      width: 1100,
      height: 640,
      closable: !fixo,
      minimizable: !fixo,
      layout: 'fit',
      items: [{
        xtype: 'tabpanel', itemId: 'abas', cls: 'iza-pdv-abas',
        items: [{
      title: 'Nova Venda',
      itemId: 'venda',
      layout: 'border',
      items: [
        {
          region: 'north', xtype: 'container', padding: 8, layout: 'hbox', cls: 'iza-filtro',
          items: [{
            xtype: 'textfield', itemId: 'entrada', flex: 1, fieldLabel: 'Produto', labelWidth: 60, cls: 'iza-pdv-entrada',
            emptyText: 'SKU ou nome e Enter  ·  quantidade: 5x SKU ou 0,5x SKU', enableKeyEvents: true,
            listeners: {
              specialkey: function (_c, e) {
                if (e.getKey() === e.ENTER)
                  lerEntrada()
                else if (e.getKey() === e.DOWN) {
                  var grid = janela.down('#itens')
                  if (itens.getCount())
                    grid.getView().focusRow(grid.getSelection()[0] || itens.last())
                }
              },
            },
          }, {
            xtype: 'combo', itemId: 'atendente', fieldLabel: 'Atendente', labelWidth: 70, width: 290, margin: '0 0 0 10',
            store: atendentes, queryMode: 'local', displayField: 'nome', valueField: 'id', value: logado.id || null,
            editable: true, forceSelection: true, anyMatch: true, typeAhead: true,
            listeners: { select: function () { focar() } },
          }],
        },
        {
          region: 'center', xtype: 'grid', itemId: 'itens', cls: 'iza-pdv-itens', store: itens, columnLines: true, margin: '0 0 8 8',
          plugins: { ptype: 'cellediting', clicksToEdit: 1, listeners: { edit: function () { atualizar(); focar() } } },
          emptyText: '<div style="padding:20px;color:#888">Nenhum item. Bipe ou digite o produto.</div>',
          columns: [
            { xtype: 'rownumberer', width: 36 },
            { text: 'SKU', dataIndex: 'sku', width: 160, renderer: Iza.fmt.html },
            { text: 'Produto', dataIndex: 'nome', flex: 1, renderer: Iza.fmt.html },
            {
              text: 'Qtd.', dataIndex: 'quantidade', width: 65, align: 'right', renderer: Iza.fmt.quantidade,
              editor: { xtype: 'numberfield', minValue: 0.001, decimalPrecision: 3, hideTrigger: true },
            },
            { text: 'Un.', dataIndex: 'unidade', width: 50, renderer: sigla },
            { text: 'Preço', dataIndex: 'preco', width: 90, align: 'right', renderer: Iza.fmt.real },
            { text: 'Total', dataIndex: 'total', width: 100, align: 'right', renderer: function (v) { return '<b>' + Iza.fmt.real(v) + '</b>' } },
          ],
          listeners: {
            beforeedit: function () { return !estado.concluida },
            validateedit: function (_e, ctx) {
              if (!(ctx.value > 0))
                return false
              ctx.record.set('total', arredondar(ctx.record.get('preco') * ctx.value, 2))
            },
          },
        },
        {
          region: 'east', xtype: 'panel', width: 300, bodyPadding: 10, margin: '0 8 8 8', layout: { type: 'vbox', align: 'stretch' },
          items: [
            { xtype: 'component', itemId: 'total', cls: 'iza-pdv-total' },
            { xtype: 'component', itemId: 'situacao', cls: 'iza-pdv-situacao', margin: '8 0' },
            // as formas de pagamento em 2x2
            {
              xtype: 'container', layout: { type: 'hbox', align: 'stretch' }, defaults: { flex: 1 },
              items: [Ext.apply(botaoMeio('P'), { margin: '0 3 0 0' }), Ext.apply(botaoMeio('R'), { margin: '0 0 0 3' })],
            },
            {
              xtype: 'container', layout: { type: 'hbox', align: 'stretch' }, defaults: { flex: 1 }, margin: '8 0 0 0',
              items: [
                Ext.apply(botaoMeio('D'), { margin: '0 3 0 0' }),
                {
                  xtype: 'button', itemId: 'outros', scale: 'large', cls: 'iza-pdv-botao', margin: '0 0 0 3', text: '<b>F6</b> &nbsp;Outros',
                  handler: function () { Ext.Msg.alert('Outros', 'Crédito, a prazo e pagamento dividido: em breve.', focar) },
                },
              ],
            },
            // espaço livre: aqui entra o QR Code do Pix depois
            { xtype: 'component', itemId: 'qrcode', flex: 1, cls: 'iza-pdv-qrcode' },
            {
              xtype: 'button', itemId: 'concluir', scale: 'large', cls: 'iza-pdv-concluir', text: '<b>F9</b> &nbsp;Concluir venda',
              handler: concluir,
            },
            { xtype: 'button', itemId: 'nfce', scale: 'large', hidden: true, margin: '8 0 0 0', cls: 'iza-pdv-botao', text: '<b>F8</b> &nbsp;Emitir NFC-e', handler: nfce },
            { xtype: 'button', itemId: 'nova', scale: 'large', hidden: true, margin: '8 0 0 0', cls: 'iza-pdv-botao', text: '<b>Enter</b> &nbsp;Próxima venda', handler: nova },
          ],
        },
      ],
      bbar: [{ xtype: 'tbtext', text: 'F2 Pix · F3 Dinheiro · F4 Débito · F6 Outros · F7 altera a quantidade · Del remove item · F9 Concluir · Esc limpa' }],
        },
        // Consulta: as Movimentações (operações, pagamentos e o caixa) para o atendente conferir o dia
        Iza.movimentacoes.painel({ title: 'Consulta', itemId: 'consulta' })],
        listeners: {
          tabchange: function (_t, aba) {
            if (aba.itemId === 'consulta')
              aba.carregar()
            else
              focar()
          },
        },
      }],
    })
    var naVenda = function () { return janela.down('#abas').getActiveTab().itemId === 'venda' }

    // atalhos: só com o PDV à frente e sem uma mensagem/janela modal aberta por cima
    var TECLAS = { 113: 'F2', 114: 'F3', 115: 'F4', 117: 'F6', 118: 'F7', 119: 'F8', 120: 'F9' }
    function teclado(e) {
      // o foco precisa estar no PDV (ou solto na página): com outra janela do admin à frente, as teclas são dela
      var foco = document.activeElement
      var noPdv = janela.el && (!foco || foco === document.body || janela.el.contains(foco))
      if (janela.destroyed || !janela.isVisible() || !noPdv || !naVenda() || Ext.Msg.isVisible()
        || Ext.ComponentQuery.query('window[modal=true]{isVisible()}').length)
        return
      var k = e.getKey()
      var tecla = TECLAS[k]
      if (tecla) {
        e.preventDefault()
        if (tecla === 'F2') pagar('P')
        else if (tecla === 'F3') pagar('R')
        else if (tecla === 'F4') pagar('D')
        else if (tecla === 'F6') janela.down('#outros').handler()
        else if (tecla === 'F7') editarItem(true)
        else if (tecla === 'F8') nfce()
        else if (tecla === 'F9') concluir()
        return
      }
      if (k === e.ESC) {
        e.preventDefault()
        return limpar()
      }
      if (k === e.ENTER && estado.concluida) {
        e.preventDefault()
        return nova()
      }
      // Del remove o item selecionado (o último bipado já fica selecionado): no grid ou no campo do produto vazio.
      // Digitando no campo (com texto) ou editando a quantidade, o Del apaga o texto normalmente
      if (k === e.DELETE) {
        var campo = janela.down('#entrada')
        var noCampo = campo.inputEl && e.target === campo.inputEl.dom
        if (noCampo ? !campo.getValue() : !e.getTarget('input')) {
          e.preventDefault()
          editarItem(false)
        }
      }
    }
    Ext.getDoc().on('keydown', teclado)
    janela.on('destroy', function () { Ext.getDoc().un('keydown', teclado) })
    janela.on('activate', focar)

    aberta = janela
    atualizar()
    focar()
    return janela
  }

  // vários produtos para o termo: lista pequena (setas + Enter ou duplo clique)
  function escolher(lista, depois) {
    var store = Ext.create('Ext.data.Store', { fields: ['id', 'sku', 'nome', 'unidade', 'preco', 'desconto'], data: lista })
    var escolhido = function (r) { janela.destroy(); depois(r.getData()) }
    var janela = Ext.create('Ext.window.Window', {
      title: 'Escolha o produto',
      modal: true,
      width: 620,
      height: 340,
      layout: 'fit',
      items: [{
        xtype: 'grid', store: store, columnLines: true,
        columns: [
          { text: 'SKU', dataIndex: 'sku', width: 110, renderer: Iza.fmt.html },
          { text: 'Produto', dataIndex: 'nome', flex: 1, renderer: Iza.fmt.html },
          { text: 'Un.', dataIndex: 'unidade', width: 50, renderer: function (u) { var x = Iza.unidade(u && u.id ? u.id : u); return x ? x.sigla : '' } },
          { text: 'Preço', width: 90, align: 'right', renderer: function (_v, _m, r) { return Iza.fmt.real(precoFinal(r.getData())) } },
        ],
        listeners: {
          itemdblclick: function (_g, r) { escolhido(r) },
          itemkeydown: function (_v, r, _i, _n, e) { if (e.getKey() === e.ENTER) escolhido(r) },
        },
      }],
    })
    janela.show()
    var grid = janela.down('grid')
    grid.getSelectionModel().select(0)
    grid.getView().focusRow(0)
  }

  Iza.desktop.registrar('pdv', abrir)
  return { abrir: abrir }
})()
