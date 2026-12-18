// Sessão do Simples PDV: o token (JWT) e a empresa ativa, guardados no navegador (chaves próprias, separadas do
// izapay-web). Expirou o token: volta ao login
window.Iza = window.Iza || {}

Iza.sessao = (function () {
  var CHAVE = 'simples-pdv-sessao'

  function ler() {
    try {
      return JSON.parse(localStorage.getItem(CHAVE) || 'null')
    }
    catch (e) {
      return null
    }
  }

  function gravar(sessao) {
    try {
      if (sessao)
        localStorage.setItem(CHAVE, JSON.stringify(sessao))
      else
        localStorage.removeItem(CHAVE)
    }
    catch (e) { /* sem armazenamento: vale só nesta aba */ }
    atualSalva = sessao
  }

  var atualSalva = ler()

  // validade do JWT pelo "exp" (segundos)
  function valido(token) {
    try {
      var bruto = String(token || '').replace(/^Bearer\s+/i, '').split('.')[1]
      var payload = JSON.parse(atob(bruto.replace(/-/g, '+').replace(/_/g, '/')))
      return !!payload.exp && Date.now() < payload.exp * 1000
    }
    catch (e) {
      return false
    }
  }

  return {
    // { token, usuario, empresas, empresa, inicio } ou null
    atual: function () {
      return atualSalva && valido(atualSalva.token) ? atualSalva : null
    },
    entrar: function (dados, empresa) {
      gravar({
        token: dados.token,
        usuario: dados.usuario,
        empresas: dados.empresas || (dados.empresa ? [dados.empresa] : []),
        empresa: empresa || dados.empresa || null,
        inicio: Ext.Date.format(new Date(), 'd/m/Y H:i'),
      })
    },

    sair: function () {
      gravar(null)
      window.location.reload()
    },
    // a API respondeu 401: avisa uma vez e volta ao login
    expirou: function () {
      if (!atualSalva)
        return
      gravar(null)
      Ext.Msg.alert('Sessão expirada', 'Faça login novamente.', function () {
        window.location.reload()
      })
    },
  }
})()
