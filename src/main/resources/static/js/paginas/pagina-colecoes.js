import { criarIcone } from "../componentes/icones.js";
import { estadoAplicacao, selecionarColecao } from "../estado.js";
import { renderizarErro } from "../render.js";

export function montarPaginaColecoes(container, contexto) {
    container.replaceChildren();

    const cabecalho = document.createElement("section");
    cabecalho.className = "cabecalho-pagina";

    const titulo = document.createElement("h1");
    titulo.className = "titulo-principal";
    titulo.append(document.createTextNode("Minhas "));
    const destaque = document.createElement("span");
    destaque.className = "titulo-destaque";
    destaque.textContent = "Coleções";
    titulo.appendChild(destaque);

    const subtitulo = document.createElement("p");
    subtitulo.className = "subtitulo-pagina";
    subtitulo.textContent = "Escolha uma coleção configurada para fazer perguntas ou enviar novos documentos.";

    cabecalho.append(titulo, subtitulo);

    const secaoErro = document.createElement("section");
    secaoErro.className = "cartao cartao-erro";
    secaoErro.setAttribute("role", "alert");
    secaoErro.setAttribute("aria-live", "assertive");
    secaoErro.hidden = true;

    const grade = document.createElement("section");
    grade.className = "grade-colecoes";
    grade.setAttribute("aria-label", "Lista de coleções");

    container.append(cabecalho, secaoErro, grade);

    function renderizarLista() {
        secaoErro.hidden = true;
        secaoErro.replaceChildren();
        grade.replaceChildren();

        if (estadoAplicacao.erroColecoes) {
            renderizarErro(estadoAplicacao.erroColecoes, secaoErro, contexto.recarregarColecoes);
            return;
        }

        if (estadoAplicacao.colecoes.length === 0) {
            const vazio = document.createElement("div");
            vazio.className = "cartao estado-vazio";
            vazio.textContent = "Nenhuma coleção configurada em tutor.colecoes.";
            grade.appendChild(vazio);
            return;
        }

        for (const colecao of estadoAplicacao.colecoes) {
            const cartao = document.createElement("article");
            cartao.className = "cartao-colecao";

            const topo = document.createElement("div");
            topo.className = "colecao-topo";

            const icone = document.createElement("span");
            icone.className = "sugestao-icone";
            icone.appendChild(criarIcone("pasta"));

            const nome = document.createElement("h2");
            nome.className = "colecao-nome";
            nome.textContent = colecao;

            topo.append(icone, nome);

            const acoes = document.createElement("div");
            acoes.className = "colecao-acoes";

            const botaoPerguntar = document.createElement("button");
            botaoPerguntar.type = "button";
            botaoPerguntar.className = "botao-primario";
            botaoPerguntar.append(criarIcone("chat"), document.createTextNode("Perguntar"));
            botaoPerguntar.addEventListener("click", () => {
                selecionarColecao(colecao);
                contexto.navegar("/pergunta");
            });

            const botaoEnviar = document.createElement("button");
            botaoEnviar.type = "button";
            botaoEnviar.className = "botao-secundario";
            botaoEnviar.append(criarIcone("upload"), document.createTextNode("Documentos"));
            botaoEnviar.addEventListener("click", () => {
                selecionarColecao(colecao);
                contexto.navegar("/documentos");
            });

            acoes.append(botaoPerguntar, botaoEnviar);
            cartao.append(topo, acoes);
            grade.appendChild(cartao);
        }
    }

    renderizarLista();

    return {
        atualizarColecoes: renderizarLista
    };
}
