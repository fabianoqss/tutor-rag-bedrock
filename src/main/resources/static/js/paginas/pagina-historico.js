import { criarIcone } from "../componentes/icones.js";
import {
    estadoAplicacao,
    lerHistorico,
    limparHistorico,
    selecionarColecao
} from "../estado.js";
import { formatarDataHora } from "../render.js";

export function montarPaginaHistorico(container, contexto) {
    container.replaceChildren();

    const cabecalho = document.createElement("section");
    cabecalho.className = "cabecalho-pagina";

    const linhaTitulo = document.createElement("div");
    linhaTitulo.className = "cabecalho-pagina-linha";

    const blocoTextos = document.createElement("div");
    const titulo = document.createElement("h1");
    titulo.className = "titulo-principal";
    titulo.append(document.createTextNode("Histórico de "));
    const destaque = document.createElement("span");
    destaque.className = "titulo-destaque";
    destaque.textContent = "Perguntas";
    titulo.appendChild(destaque);

    const subtitulo = document.createElement("p");
    subtitulo.className = "subtitulo-pagina";
    subtitulo.textContent = "Clique em uma pergunta para reabri-la preenchida na tela de Nova Pergunta.";

    blocoTextos.append(titulo, subtitulo);

    const botaoLimpar = document.createElement("button");
    botaoLimpar.type = "button";
    botaoLimpar.className = "botao-perigo";
    botaoLimpar.append(criarIcone("lixeira"), document.createTextNode("Limpar histórico"));

    linhaTitulo.append(blocoTextos, botaoLimpar);
    cabecalho.appendChild(linhaTitulo);

    const avisoLocal = document.createElement("p");
    avisoLocal.className = "cartao-aviso";
    avisoLocal.textContent = "Este histórico fica salvo apenas neste navegador (até 50 perguntas). Nenhuma resposta é armazenada e nada é enviado para o servidor.";

    const areaLista = document.createElement("section");
    areaLista.setAttribute("aria-label", "Perguntas recentes");

    container.append(cabecalho, avisoLocal, areaLista);

    function renderizarLista() {
        areaLista.replaceChildren();
        const itens = lerHistorico();
        botaoLimpar.disabled = itens.length === 0;

        if (itens.length === 0) {
            const vazio = document.createElement("div");
            vazio.className = "cartao estado-vazio";
            vazio.textContent = "Nenhuma pergunta registrada neste navegador ainda.";
            areaLista.appendChild(vazio);
            return;
        }

        const lista = document.createElement("ul");
        lista.className = "lista-historico";

        for (const item of itens) {
            const li = document.createElement("li");
            const botao = document.createElement("button");
            botao.type = "button";
            botao.className = "item-historico";

            const meta = document.createElement("div");
            meta.className = "historico-meta";

            const colecaoTag = document.createElement("span");
            colecaoTag.className = "historico-colecao";
            colecaoTag.textContent = item.colecao;

            const dataSpan = document.createElement("span");
            dataSpan.textContent = formatarDataHora(item.data);

            meta.append(colecaoTag, dataSpan);

            const perguntaSpan = document.createElement("span");
            perguntaSpan.className = "historico-pergunta";
            perguntaSpan.textContent = item.pergunta;

            botao.append(meta, perguntaSpan);
            botao.addEventListener("click", () => {
                selecionarColecao(item.colecao);
                estadoAplicacao.rascunhoPergunta = item.pergunta;
                contexto.navegar("/pergunta");
            });

            li.appendChild(botao);
            lista.appendChild(li);
        }

        areaLista.appendChild(lista);
    }

    botaoLimpar.addEventListener("click", () => {
        limparHistorico();
        renderizarLista();
    });

    renderizarLista();

    return {};
}
