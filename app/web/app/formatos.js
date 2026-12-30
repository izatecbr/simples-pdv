// Formatos do Simples PDV (os mesmos do izapay-web): CPF/CNPJ, celular, CEP e datas
window.Iza = window.Iza || {}

// o nome da loja nas telas e nos cupons: fixo por enquanto, no lugar do nome da empresa cadastrada
Iza.LOJA = 'LOJAS e CONVENIENCIA'

Iza.fmt = {
  digitos: function (valor) {
    return String(valor == null ? '' : valor).replace(/\D/g, '')
  },
  cpfCnpj: function (valor) {
    var d = Iza.fmt.digitos(valor)
    if (d.length === 11)
      return d.replace(/^(\d{3})(\d{3})(\d{3})(\d{2})$/, '$1.$2.$3-$4')
    if (d.length === 14)
      return d.replace(/^(\d{2})(\d{3})(\d{3})(\d{4})(\d{2})$/, '$1.$2.$3/$4-$5')
    return d
  },
  celular: function (valor) {
    var d = Iza.fmt.digitos(valor)
    if (d.length === 11)
      return d.replace(/^(\d{2})(\d{5})(\d{4})$/, '($1) $2-$3')
    if (d.length === 10)
      return d.replace(/^(\d{2})(\d{4})(\d{4})$/, '($1) $2-$3')
    return d
  },
  cep: function (valor) {
    var d = Iza.fmt.digitos(valor)
    return d.length === 8 ? d.replace(/^(\d{5})(\d{3})$/, '$1-$2') : d
  },
  // yyyy-MM-dd -> dd/MM/yyyy
  data: function (iso) {
    return iso ? String(iso).slice(8, 10) + '/' + String(iso).slice(5, 7) + '/' + String(iso).slice(0, 4) : ''
  },
  // a validade do lote (yyyy-MM-dd); vencida, em vermelho
  validade: function (iso) {
    if (!iso) return ''
    return iso < Ext.Date.format(new Date(), 'Y-m-d') ? '<b style="color:#c62828" data-qtip="Vencido">' + Iza.fmt.data(iso) + '</b>' : Iza.fmt.data(iso)
  },
  // o texto com < > & escapado (para os renderers do grid)
  html: function (texto) {
    return Ext.String.htmlEncode(texto == null ? '' : String(texto))
  },
  real: function (v) {
    return Ext.util.Format.number(v || 0, '0.000,00/i')
  },
  quantidade: function (v) {
    return Ext.util.Format.number(v || 0, '0.000,###/i')
  },
}

// Unidades (espelho do enum UnidadeMedida da API; casas = decimais da quantidade). venda = produto de venda; de compra (CX, FRD...) = produto de
// COMPRA (liga ao de venda pela conversão). cadastro = as oferecidas no cadastro de produtos (as outras vêm da nota)
Iza.UNIDADES = [
  { id: 'UN', sigla: 'UN', legenda: 'Unidade', casas: 0, venda: true, cadastro: true },
  { id: 'KG', sigla: 'KG', legenda: 'Quilograma', casas: 3, venda: true, cadastro: true },
  { id: 'LT', sigla: 'L', legenda: 'Litro', casas: 3, venda: true, cadastro: true },
  { id: 'DIA', sigla: 'D', legenda: 'Dia', casas: 0, venda: true, cadastro: true },
  { id: 'HORA', sigla: 'H', legenda: 'Hora', casas: 0, venda: true, cadastro: true },
  { id: 'PC', sigla: 'PC', legenda: 'Peça', casas: 0, venda: false, cadastro: true },
  { id: 'PCT', sigla: 'PCT', legenda: 'Pacote', casas: 0, venda: false, cadastro: true },
  { id: 'FRD', sigla: 'FRD', legenda: 'Fardo', casas: 0, venda: false, cadastro: true },
  { id: 'SC', sigla: 'SC', legenda: 'Saco', casas: 0, venda: false, cadastro: true },
  { id: 'CX', sigla: 'CX', legenda: 'Caixa', casas: 0, venda: false, cadastro: true },
  { id: 'SCO', sigla: 'SCO', legenda: 'Saco', casas: 0, venda: false, cadastro: true },
  { id: 'GR', sigla: 'G', legenda: 'Grama', casas: 3, venda: false, cadastro: true },
]
// a unidade pelo id do enum (as que só vêm da nota, ex.: LATA, aparecem pelo próprio id)
Iza.unidade = function (id) {
  return Ext.Array.findBy(Iza.UNIDADES, function (u) { return u.id === id }) || (id ? { id: id, sigla: id, legenda: id, casas: /^(G|L)$/.test(id) ? 3 : 0, venda: false } : null)
}
