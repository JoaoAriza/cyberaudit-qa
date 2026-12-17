describe('UI-02: Iniciar scan, visualizar resultado e verificar histórico', () => {
    const alvoUrl = 'wiremock:8080/health';

    function formatarDataHora(date) {
        const data = date.toLocaleDateString('pt-BR', {
            day: '2-digit',
            month: '2-digit',
            year: 'numeric'
        });
        const hora = date.toLocaleTimeString('pt-BR', {
            hour: '2-digit',
            minute: '2-digit'
        });
        return `${data} ${hora}`;
    }

    beforeEach(() => {
        cy.task('forgeToken', { email: Cypress.env('emailPro') }).then((token) => {
            cy.visit('/', {
                onBeforeLoad: (win) => {
                    win.localStorage.setItem(Cypress.env('tokenKey'), token);
                }
            });
        });
        cy.contains('button', 'PDF').should('be.visible');
    });

    it('Deve executar o scan de um alvo, exibir a pontuação e registrá-lo no histórico', () => {
        let horaAntesDoClique;
        let horaAposResultado;

        cy.intercept('POST', '**/scan/async*').as('scanAsync');

        cy.get('input[placeholder="example.com"]')
            .clear()
            .type(alvoUrl);

        cy.then(() => {
            horaAntesDoClique = formatarDataHora(new Date());
        });

        cy.contains('button', '◈ Scan').click();

        cy.wait('@scanAsync').then((interception) => {
            expect(interception.request.query.url).to.equal(alvoUrl);
            expect(interception.response?.statusCode).to.equal(202);
        });

        cy.contains('/100', { timeout: 60000 }).should('be.visible').then(() => {
            horaAposResultado = formatarDataHora(new Date());
        });

        cy.contains('button', 'Histórico').click();

        cy.contains('code', /^wiremock$/)
            .closest('button')
            .should('be.visible')
            .invoke('text')
            .then((textoCard) => {
                const esperadoAntes = `Último scan: ${horaAntesDoClique}`;
                const esperadoDepois = `Último scan: ${horaAposResultado}`;
                const bateuHorario =
                    textoCard.includes(esperadoAntes) || textoCard.includes(esperadoDepois);

                expect(
                    bateuHorario,
                    `Esperava encontrar "${esperadoAntes}" ou "${esperadoDepois}" no card do host wiremock, mas veio: "${textoCard.trim()}"`
                ).to.be.true;
            });
    });
});