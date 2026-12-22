// Chamadas à API do IzaPay (a mesma do izapay-web): /api na frente (o servidor.js ou o nginx levam para a API), o
// token no Authorization e a empresa ativa no x-empresa. Resposta: { success, status: { code, message }, body, page }
window.Iza = window.Iza || {}

Iza.api = (function () {
  var BASE = '/api'

  function cabecalhos() {
    var s = Iza.sessao.atual()
    var h = { 'Content-Type': 'application/json' }
    if (s && s.token)
      h.Authorization = s.token
    // sem x-empresa: é uma empresa por instalação, e a API sabe qual é (inclusive logo depois de cadastrar)
    return h
  }

  function url(caminho, params) {
    var q = []
    Ext.Object.each(params || {}, function (chave, valor) {
      if (valor !== undefined && valor !== null && valor !== '')
        q.push(encodeURIComponent(chave) + '=' + encodeURIComponent(valor))
    })
    return BASE + caminho + (q.length ? '?' + q.join('&') : '')
  }

  function chamar(metodo, caminho, corpo, params) {
    return fetch(url(caminho, params), {
      method: metodo,
      headers: cabecalhos(),
      body: corpo === undefined ? undefined : JSON.stringify(corpo),
    }).then(function (resposta) {
      // 401 ou 403: o token não vale mais (expirou ou é de outra instalação); regra de negócio vem como 409
      if ((resposta.status === 401 || resposta.status === 403) && caminho.indexOf('/acessos/login') < 0)
        Iza.sessao.expirou()
      return resposta.json().catch(function () { return {} }).then(function (json) {
        var status = json.status || { code: resposta.status }
        var sucesso = resposta.ok && json.success !== false && status.success !== false
        return { success: sucesso, status: status, body: json.body, page: json.page }
      })
    }, function () {
      return { success: false, status: { message: 'Sem conexão com a API. Confira se ela está no ar.' }, body: null }
    })
  }

  // a mensagem de erro da API (ou a padrão), para o Ext.Msg
  function falha(resposta, padrao) {
    var s = (resposta && resposta.status) || {}
    Ext.Msg.alert('Atenção', Ext.String.htmlEncode(s.message || padrao || 'Não foi possível concluir.')
      + (s.suggestion ? '<br><br>' + Ext.String.htmlEncode(s.suggestion) : ''))
  }

  // lista paginada pela API (page 0-based + size, o corpo em body, o total em page.totalElements). params: função que
  // devolve os filtros a cada carga (ex.: o campo de busca)
  function storePaginado(caminho, campos, params, porPagina) {
    var store = Ext.create('Ext.data.Store', {
      fields: campos,
      pageSize: porPagina || 25,
      proxy: {
        type: 'ajax',
        url: BASE + caminho,
        noCache: false,
        pageParam: '',
        startParam: '',
        limitParam: 'size',
        reader: { type: 'json', rootProperty: 'body', totalProperty: 'page.totalElements' },
        listeners: { exception: function (_p, resposta) { if (resposta.status === 401 || resposta.status === 403) Iza.sessao.expirou() } },
      },
      listeners: {
        beforeload: function (s, operacao) {
          var proxy = s.getProxy()
          proxy.setHeaders(cabecalhos())
          proxy.extraParams = {}
          proxy.setExtraParam('page', operacao.getPage() - 1)
          Ext.Object.each(params ? params() : {}, function (chave, valor) {
            if (valor !== undefined && valor !== null && valor !== '')
              proxy.setExtraParam(chave, valor)
          })
        },
      },
    })
    return store
  }

  return {
    BASE: BASE,
    cabecalhos: cabecalhos,
    falha: falha,
    storePaginado: storePaginado,
    get: function (caminho, params) { return chamar('GET', caminho, undefined, params) },
    post: function (caminho, corpo) { return chamar('POST', caminho, corpo) },
    put: function (caminho, corpo) { return chamar('PUT', caminho, corpo) },
    patch: function (caminho, corpo) { return chamar('PATCH', caminho, corpo) },
    excluir: function (caminho) { return chamar('DELETE', caminho) },
  }
})()
