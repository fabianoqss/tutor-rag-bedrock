import { ErroApi, perguntar } from "../api.js";
import { criarIcone } from "../componentes/icones.js";
import {
    estadoAplicacao,
    registrarNoHistorico,
    selecionarColecao
} from "../estado.js";
import {
    preencherColecoes,
    renderizarErro,
    renderizarFontes,
    renderizarMarkdownSeguro
} from "../render.js";

const LIMITE_CARACTERES = 2000;
const LIMITE_AVISO_CARACTERES = 1800;

const SUGESTOES_FIXAS = [
    {
        icone: "diagrama",
        texto: "Resuma os principais tópicos desta coleção"
    },
    {
        icone: "varinha",
        texto: "Quais conceitos são mais importantes?"
    },
    {
        icone: "documento",
        texto: "Quais documentos estão incluídos nesta coleção?"
    }
];

function validarFormulario(pergunta, colecao) {
    const erros = [];
    if (!colecao) {
        erros.push({ campo: "colecao", mensagem: "Selecione uma coleção." });
    }
    if (!pergunta.trim()) {
        erros.push({ campo: "pergunta", mensagem: "Pergunta não pode ser vazia." });
    } else if (pergunta.length > LIMITE_CARACTERES) {
        erros.push({ campo: "pergunta", mensagem: `Pergunta deve ter no máximo ${LIMITE_CARACTERES} caracteres.` });
    }
    return erros;
}

export function montarPaginaPergunta(container, contexto) {
    container.replaceChildren();

    let enviando = false;

    const cabecalho = document.createElement("section");
    cabecalho.className = "cabecalho-pagina";

    const tituloPrincipal = document.createElement("h1");
    tituloPrincipal.className = "titulo-principal";
    tituloPrincipal.append(document.createTextNode("Tutor "));
    const destaque = document.createElement("span");
    destaque.className = "titulo-destaque";
    destaque.textContent = "RAG";
    tituloPrincipal.appendChild(destaque);

    const subtitulo = document.createElement("p");
    subtitulo.className = "subtitulo-pagina";
    subtitulo.textContent = "Faça perguntas sobre os documentos de uma coleção e receba respostas com as fontes citadas.";

    cabecalho.append(tituloPrincipal, subtitulo);

    const cartaoPergunta = document.createElement("section");
    cartaoPergunta.className = "cartao";
    cartaoPergunta.setAttribute("aria-labelledby", "titulo-nova-pergunta");

    const cartaoCabecalho = document.createElement("div");
    cartaoCabecalho.className = "cartao-cabecalho";

    const cartaoIcone = document.createElement("span");
    cartaoIcone.className = "cartao-icone";
    cartaoIcone.appendChild(criarIcone("chat"));

    const tituloCartao = document.createElement("h2");
    tituloCartao.id = "titulo-nova-pergunta";
    tituloCartao.className = "cartao-titulo";
    tituloCartao.textContent = "Nova pergunta";

    cartaoCabecalho.append(cartaoIcone, tituloCartao);

    const formulario = document.createElement("form");
    formulario.id = "formulario-pergunta";
    formulario.className = "formulario";
    formulario.noValidate = true;

    const grupoColecao = document.createElement("div");
    grupoColecao.className = "campo";

    const labelColecao = document.createElement("label");
    labelColecao.htmlFor = "colecao";
    labelColecao.textContent = "Coleção";

    const seletorWrapper = document.createElement("div");
    seletorWrapper.className = "seletor-wrapper";

    const iconeBanco = document.createElement("span");
    iconeBanco.className = "seletor-icone-esquerda";
    iconeBanco.appendChild(criarIcone("banco"));

    const selectColecao = document.createElement("select");
    selectColecao.id = "colecao";
    selectColecao.name = "colecao";
    selectColecao.required = true;

    const iconeSeta = document.createElement("span");
    iconeSeta.className = "seletor-icone-direita";
    iconeSeta.appendChild(criarIcone("setaBaixo"));

    seletorWrapper.append(iconeBanco, selectColecao, iconeSeta);
    grupoColecao.append(labelColecao, seletorWrapper);

    const grupoPergunta = document.createElement("div");
    grupoPergunta.className = "campo";

    const labelPergunta = document.createElement("label");
    labelPergunta.htmlFor = "pergunta";
    labelPergunta.textContent = "Pergunta";

    const caixaPergunta = document.createElement("div");
    caixaPergunta.className = "caixa-pergunta";

    const campoPergunta = document.createElement("textarea");
    campoPergunta.id = "pergunta";
    campoPergunta.name = "pergunta";
    campoPergunta.rows = 4;
    campoPergunta.maxLength = LIMITE_CARACTERES;
    campoPergunta.required = true;
    campoPergunta.placeholder = "Digite sua pergunta sobre os documentos desta coleção...";
    campoPergunta.setAttribute("aria-describedby", "dica-atalho contador-caracteres");
    campoPergunta.value = estadoAplicacao.rascunhoPergunta || "";

    const barraInferior = document.createElement("div");
    barraInferior.className = "barra-inferior-campo";

    const atalhosEsquerda = document.createElement("div");
    atalhosEsquerda.className = "atalhos-esquerda";

    const pilulaAtalho = document.createElement("span");
    pilulaAtalho.id = "dica-atalho";
    pilulaAtalho.className = "pilula-atalho";
    pilulaAtalho.append(criarIcone("teclado"), document.createTextNode("Ctrl + Enter para enviar"));

    const botaoAnexo = document.createElement("button");
    botaoAnexo.type = "button";
    botaoAnexo.className = "botao-anexo";
    botaoAnexo.title = "Enviar documento para esta coleção";
    botaoAnexo.setAttribute("aria-label", "Enviar documento para esta coleção");
    botaoAnexo.appendChild(criarIcone("documento"));
    botaoAnexo.addEventListener("click", () => {
        if (selectColecao.value) {
            selecionarColecao(selectColecao.value);
        }
        contexto.navegar("/documentos");
    });

    atalhosEsquerda.append(pilulaAtalho, botaoAnexo);

    const contadorCaracteres = document.createElement("span");
    contadorCaracteres.id = "contador-caracteres";
    contadorCaracteres.className = "contador";

    barraInferior.append(atalhosEsquerda, contadorCaracteres);
    caixaPergunta.append(campoPergunta, barraInferior);
    grupoPergunta.append(labelPergunta, caixaPergunta);

    const acoes = document.createElement("div");
    acoes.className = "acoes-formulario";

    const botaoPerguntar = document.createElement("button");
    botaoPerguntar.id = "botao-perguntar";
    botaoPerguntar.type = "submit";
    botaoPerguntar.className = "botao-primario";

    const textoBotao = document.createElement("span");
    textoBotao.textContent = "Perguntar";
    botaoPerguntar.append(criarIcone("enviar"), textoBotao);

    acoes.appendChild(botaoPerguntar);
    formulario.append(grupoColecao, grupoPergunta, acoes);
    cartaoPergunta.append(cartaoCabecalho, formulario);

    const secaoErro = document.createElement("section");
    secaoErro.id = "secao-erro";
    secaoErro.className = "cartao cartao-erro";
    secaoErro.setAttribute("role", "alert");
    secaoErro.setAttribute("aria-live", "assertive");
    secaoErro.hidden = true;

    const secaoResposta = document.createElement("section");
    secaoResposta.id = "secao-resposta";
    secaoResposta.className = "cartao";
    secaoResposta.setAttribute("aria-live", "polite");
    secaoResposta.setAttribute("aria-busy", "false");
    secaoResposta.hidden = true;

    const estadoCarregando = document.createElement("div");
    estadoCarregando.id = "estado-carregando";
    estadoCarregando.className = "carregando";
    estadoCarregando.hidden = true;

    const spinner = document.createElement("span");
    spinner.className = "spinner";
    spinner.setAttribute("aria-hidden", "true");

    const textoCarregando = document.createElement("span");
    textoCarregando.textContent = "Consultando documentos e gerando resposta...";
    estadoCarregando.append(spinner, textoCarregando);

    const conteudoResposta = document.createElement("div");
    conteudoResposta.id = "conteudo-resposta";
    conteudoResposta.hidden = true;

    const tituloResposta = document.createElement("h2");
    tituloResposta.className = "cartao-titulo";
    tituloResposta.textContent = "Resposta";

    const textoResposta = document.createElement("div");
    textoResposta.id = "texto-resposta";
    textoResposta.className = "texto-resposta";

    const blocoFontes = document.createElement("div");
    blocoFontes.id = "bloco-fontes";
    blocoFontes.className = "bloco-fontes";

    const tituloFontes = document.createElement("h3");
    tituloFontes.className = "titulo-fontes";
    tituloFontes.textContent = "Fontes";

    const listaFontes = document.createElement("ul");
    listaFontes.id = "lista-fontes";
    listaFontes.className = "lista-fontes";

    const avisoSemFontes = document.createElement("p");
    avisoSemFontes.id = "aviso-sem-fontes";
    avisoSemFontes.className = "aviso-sem-fontes";
    avisoSemFontes.textContent = "Esta resposta não veio dos documentos desta coleção.";
    avisoSemFontes.hidden = true;

    blocoFontes.append(tituloFontes, listaFontes, avisoSemFontes);
    conteudoResposta.append(tituloResposta, textoResposta, blocoFontes);
    secaoResposta.append(estadoCarregando, conteudoResposta);

    const secaoSugestoes = document.createElement("section");
    secaoSugestoes.className = "secao-sugestoes";
    secaoSugestoes.setAttribute("aria-labelledby", "titulo-sugestoes");

    const tituloSugestoes = document.createElement("h2");
    tituloSugestoes.id = "titulo-sugestoes";
    tituloSugestoes.className = "titulo-sugestoes";
    tituloSugestoes.textContent = "Sugestões de perguntas para esta coleção:";

    const gradeSugestoes = document.createElement("div");
    gradeSugestoes.className = "grade-sugestoes";

    for (const sugestao of SUGESTOES_FIXAS) {
        const botaoSugestao = document.createElement("button");
        botaoSugestao.type = "button";
        botaoSugestao.className = "cartao-sugestao";

        const iconeBox = document.createElement("span");
        iconeBox.className = "sugestao-icone";
        iconeBox.appendChild(criarIcone(sugestao.icone));

        const textoSpan = document.createElement("span");
        textoSpan.className = "sugestao-texto";
        textoSpan.textContent = sugestao.texto;

        botaoSugestao.append(iconeBox, textoSpan);
        botaoSugestao.addEventListener("click", () => {
            if (enviando) {
                return;
            }
            campoPergunta.value = sugestao.texto;
            estadoAplicacao.rascunhoPergunta = sugestao.texto;
            atualizarContador();
            campoPergunta.focus();
        });

        gradeSugestoes.appendChild(botaoSugestao);
    }

    secaoSugestoes.append(tituloSugestoes, gradeSugestoes);
    container.append(cabecalho, cartaoPergunta, secaoErro, secaoResposta, secaoSugestoes);

    function ocultarErro() {
        secaoErro.hidden = true;
        secaoErro.replaceChildren();
    }

    function atualizarContador() {
        const tamanho = campoPergunta.value.length;
        contadorCaracteres.textContent = `${tamanho} / ${LIMITE_CARACTERES}`;
        contadorCaracteres.classList.toggle("contador-limite", tamanho >= LIMITE_AVISO_CARACTERES);
    }

    function atualizarControles() {
        const semColecoes = !estadoAplicacao.colecoesCarregadas;
        selectColecao.disabled = enviando || semColecoes;
        campoPergunta.disabled = enviando;
        botaoPerguntar.disabled = enviando || semColecoes;
        textoBotao.textContent = enviando ? "Consultando..." : "Perguntar";
    }

    function sincronizarColecoes() {
        if (estadoAplicacao.erroColecoes) {
            preencherColecoes(selectColecao, []);
            renderizarErro(estadoAplicacao.erroColecoes, secaoErro, contexto.recarregarColecoes);
            atualizarControles();
            return;
        }

        if (estadoAplicacao.colecoes.length === 0 && !estadoAplicacao.colecoesCarregadas) {
            selectColecao.replaceChildren();
            const carregandoOpcao = document.createElement("option");
            carregandoOpcao.value = "";
            carregandoOpcao.textContent = "Carregando coleções...";
            selectColecao.appendChild(carregandoOpcao);
            atualizarControles();
            return;
        }

        ocultarErro();
        preencherColecoes(selectColecao, estadoAplicacao.colecoes, estadoAplicacao.colecaoSelecionada);
        if (selectColecao.value) {
            selecionarColecao(selectColecao.value);
        }
        atualizarControles();
    }

    function definirEstadoCarregando(ativo) {
        enviando = ativo;
        atualizarControles();
        secaoResposta.setAttribute("aria-busy", String(ativo));

        if (ativo) {
            ocultarErro();
            conteudoResposta.hidden = true;
            estadoCarregando.hidden = false;
            secaoResposta.hidden = false;
        } else {
            estadoCarregando.hidden = true;
        }
    }

    selectColecao.addEventListener("change", () => {
        selecionarColecao(selectColecao.value);
    });

    campoPergunta.addEventListener("input", () => {
        estadoAplicacao.rascunhoPergunta = campoPergunta.value;
        atualizarContador();
    });

    campoPergunta.addEventListener("keydown", (evento) => {
        if ((evento.ctrlKey || evento.metaKey) && evento.key === "Enter" && !botaoPerguntar.disabled) {
            evento.preventDefault();
            formulario.requestSubmit();
        }
    });

    formulario.addEventListener("submit", async (evento) => {
        evento.preventDefault();
        if (enviando) {
            return;
        }

        const pergunta = campoPergunta.value;
        const colecao = selectColecao.value;
        const errosValidacao = validarFormulario(pergunta, colecao);

        if (errosValidacao.length > 0) {
            renderizarErro(
                new ErroApi({
                    titulo: "Dados inválidos",
                    detalhe: "Revise os campos antes de enviar.",
                    erros: errosValidacao
                }),
                secaoErro
            );
            return;
        }

        definirEstadoCarregando(true);

        try {
            const perguntaLimpa = pergunta.trim();
            const resultado = await perguntar(perguntaLimpa, colecao);
            registrarNoHistorico(perguntaLimpa, colecao);
            renderizarMarkdownSeguro(resultado.resposta, textoResposta);
            renderizarFontes(resultado.fontes, listaFontes, avisoSemFontes);
            conteudoResposta.hidden = false;
        } catch (erro) {
            secaoResposta.hidden = true;
            renderizarErro(erro, secaoErro);
        } finally {
            definirEstadoCarregando(false);
        }
    });

    atualizarContador();
    sincronizarColecoes();

    return {
        atualizarColecoes: sincronizarColecoes
    };
}
