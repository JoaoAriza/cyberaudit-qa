describe('AUTH-04 na tela: código do 2FA só vale uma vez', () => {
    const email = Cypress.env('emailAuth04Ui');
    const password = Cypress.env('password');

    function submeterCredenciais(targetEmail, targetPassword) {
        cy.get('form').filter(':visible').first().within(() => {
            cy.get('input[type="email"], input[name="email"]').first().clear().type(targetEmail);
            cy.get('input[type="password"], input[name="password"]').first().clear().type(targetPassword, { log: false });
            cy.contains('button[type="submit"], button', /^Entrar$/i).click();
        });
    }

    function campoCodigoTotp() {
        return cy.get('input[autocomplete="one-time-code"], input[name*="totp" i], input[name*="code" i], input[placeholder*="código" i], input[type="text"], input[type="tel"]')
            .filter(':visible')
            .first();
    }

    function confirmaCodigoTotp(codigo) {
        campoCodigoTotp().clear().type(codigo, { log: false });
        cy.contains('button', /confirmar|verificar|validar|continuar|entrar/i).click();
    }

    function abrirTelaLogin() {
        cy.visit('/');
        cy.get('body').then(($body) => {
            if ($body.find('button:contains("Entrar ou criar conta"), a:contains("Entrar ou criar conta")').length > 0) {
                cy.contains('button, a', /entrar ou criar conta/i).first().click();
            } else {
                cy.contains('button, a', /^entrar$/i).first().click();
            }
        });
    }

    it('bloqueia reuso de código TOTP após login bem-sucedido e logout', () => {
        abrirTelaLogin();
        submeterCredenciais(email, password);

        cy.task('totp').then((codigoUsado) => {
            confirmaCodigoTotp(codigoUsado);
            cy.contains(/histórico/i).should('be.visible');

            cy.contains('button, a', /^sair$/i).first().click();
            cy.contains('button, a', /^entrar$/i).first().click();
            submeterCredenciais(email, password);

            confirmaCodigoTotp(codigoUsado);

            cy.contains('Código TOTP já utilizado').should('be.visible');
            campoCodigoTotp().should('be.visible');
            cy.contains(/histórico/i).should('not.exist');
        });
    });
});