// Campos numéricos do Simples PDV, digitados como no caixa: os dígitos entram pela direita e a vírgula fica fixa
// (moeda: 1 -> 0,01 · 15 -> 0,15 · 150 -> 1,50). O valor (getValue) é Number; a tela mostra 1.234,56.
//   { xtype: 'izamoeda', itemId: 'preco', value: 12.5 }              -> 2 casas
//   { xtype: 'izaquantidade', itemId: 'minimo', casas: 3 }           -> casas da unidade (Iza.unidade(id).casas)
//   campo.setCasas(n): troca as casas (ex.: mudou a unidade) mantendo o valor
window.Iza = window.Iza || {}

Ext.define('Iza.campo.Numero', {
  extend: 'Ext.form.field.Text',
  alias: 'widget.izaquantidade',
  casas: 3,
  maxDigitos: 12,
  fieldStyle: 'text-align:right',
  inputAttrTpl: 'inputmode="numeric" autocomplete="off"',

  // dígitos -> número, com as casas fixas (o texto formatado sempre tem exatamente "casas" decimais)
  rawToValue: function (raw) {
    var d = String(raw == null ? '' : raw).replace(/\D/g, '')
    return d ? Number(d) / Math.pow(10, this.casas) : 0
  },

  valueToRaw: function (valor) {
    var n = Number(valor) || 0
    var formato = this.casas ? '0.000,' + new Array(this.casas + 1).join('0') + '/i' : '0.000/i'
    return Ext.util.Format.number(n, formato)
  },

  setCasas: function (casas) {
    var valor = this.getValue()
    this.casas = casas
    this.setValue(valor)
  },

  afterRender: function () {
    this.callParent(arguments)
    var me = this
    var input = me.inputEl.dom
    var aoFim = function () { setTimeout(function () { var t = input.value.length; input.setSelectionRange(t, t) }, 0) }
    // a cada tecla: só os dígitos, limitados, reformatados com a vírgula no lugar; o cursor sempre no fim
    me.inputEl.on('input', function () {
      var d = input.value.replace(/\D/g, '').replace(/^0+/, '').slice(0, me.maxDigitos)
      input.value = me.valueToRaw(d ? Number(d) / Math.pow(10, me.casas) : 0)
      aoFim()
      me.checkChange()
    })
    me.inputEl.on('focus', aoFim)
    me.inputEl.on('click', aoFim)
  },
})

Ext.define('Iza.campo.Moeda', {
  extend: 'Iza.campo.Numero',
  alias: 'widget.izamoeda',
  casas: 2,
  maxDigitos: 11,
})

// Data digitada só com números: as barras entram sozinhas (30061984 -> 30/06/1984). Continua com o calendário
// e o getValue() é Date, como o datefield. Aceita ano com 2 dígitos (300684 -> 30/06/1984).
//   { xtype: 'izadata', itemId: 'aniversario', value: data }
Ext.define('Iza.campo.Data', {
  extend: 'Ext.form.field.Date',
  alias: 'widget.izadata',
  format: 'd/m/Y',
  altFormats: 'd/m/y|dmY|dmy',
  enforceMaxLength: true,
  maxLength: 10,
  inputAttrTpl: 'inputmode="numeric" autocomplete="off"',

  mascara: function (texto) {
    var d = String(texto || '').replace(/\D/g, '').slice(0, 8)
    return d.slice(0, 2) + (d.length > 2 ? '/' + d.slice(2, 4) : '') + (d.length > 4 ? '/' + d.slice(4) : '')
  },

  afterRender: function () {
    this.callParent(arguments)
    var me = this
    var input = me.inputEl.dom
    me.inputEl.on('input', function () {
      // mantém o cursor depois do mesmo número de dígitos (dá para corrigir no meio sem pular para o fim)
      var digitosAntes = input.value.slice(0, input.selectionStart).replace(/\D/g, '').length
      var novo = me.mascara(input.value)
      if (novo === input.value) return
      input.value = novo
      var pos = 0
      for (var vistos = 0; pos < novo.length && vistos < digitosAntes; pos++) if (/\d/.test(novo[pos])) vistos++
      if (novo[pos] === '/' && digitosAntes > 0 && pos < novo.length) pos++
      input.setSelectionRange(pos, pos)
    })
  },
})
