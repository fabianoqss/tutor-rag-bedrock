import { ErroApi, listarColecoes, perguntar } from "./api.js";
import {
    preencherColecoes,
    renderizarErro,
    renderizarFontes,
    renderizarMarkdownSeguro
} from "./render.js";

const LIMITE_CARACTERES = 2000;
const LIMITE_AVISO_CARACTERES = 1800;

const formulario = document.getElementById("formulario-pergunta");
const selectColecao = document.getElementById("colecao");
const campoPergunta = document.getElementById("pergunta");
const contadorCaracteres = document.getElementById("contador-caracteres");
const botaoPerguntar = document.getElementById("botao-perguntar");
const secaoErro = document.getElementById("secao-erro");
const secaoResposta = document.getElementById("secao-resposta");
const estadoCarregando = document.getElementById("estado-carregando");
const conteudoResposta = document.getElementById("conteudo-resposta");
const textoResposta = document.getElementById("texto-resposta");
const listaFontes = document.getElementById("lista-fontes");
const avisoSemFontes = document.getElementById("aviso-sem-fontes");
const secaoUpload = document.getElementById("secao-upload");

let colecoesCarregadas = false;
let enviando = false;

function ocultarErro() {
    secaoErro.hidden = true;
    secaoErro.replaceChildren();
}

function atualizarContador() {
    const tamanho = campoPergunta.value.length;
    contadorCaracteres.textContent = `${tamanho} / ${LIMITE_CARACTERES}`;
    contadorCaracteres.classList.toggle("contador-limite", tamanho >= LIMITE_AVISO_CARACTERES);
}

function atualizarEstadoControles() {
    const desabilitarFormulario = enviando || !colecoesCarregadas;
    selectColecao.disabled = desabilitarFormulario;
    campoPergunta.disabled = enviando;
    botaoPerguntar.disabled = desabilitarFormulario;
    botaoPerguntar.textContent = enviando ? "Consultando..." : "Perguntar";
}

function definirEstadoCarregando(ativo) {
    enviando = ativo;
    atualizarEstadoControles();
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

export async function carregarColecoes() {
    ocultarErro();
    colecoesCarregadas = false;
    atualizarEstadoControles();

    try {
        const colecoes = await listarColecoes();
        colecoesCarregadas = preencherColecoes(selectColecao, colecoes);
        if (!colecoesCarregadas) {
            renderizarErro(
                new ErroApi({
                    titulo: "Nenhuma coleção configurada",
                    detalhe: "Configure ao menos uma coleção em tutor.colecoes para fazer perguntas."
                }),
                secaoErro,
                carregarColecoes
            );
        }
    } catch (erro) {
        preencherColecoes(selectColecao, []);
        renderizarErro(erro, secaoErro, carregarColecoes);
    } finally {
        atualizarEstadoControles();
    }
}

async function enviarPergunta(evento) {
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
        const resultado = await perguntar(pergunta.trim(), colecao);
        renderizarMarkdownSeguro(resultado.resposta, textoResposta);
        renderizarFontes(resultado.fontes, listaFontes, avisoSemFontes);
        conteudoResposta.hidden = false;
    } catch (erro) {
        secaoResposta.hidden = true;
        renderizarErro(erro, secaoErro);
    } finally {
        definirEstadoCarregando(false);
    }
}

function tratarAtalhoTeclado(evento) {
    if ((evento.ctrlKey || evento.metaKey) && evento.key === "Enter" && !botaoPerguntar.disabled) {
        evento.preventDefault();
        formulario.requestSubmit();
    }
}

export function obterContextoUpload() {
    return {
        container: secaoUpload,
        recarregarColecoes: carregarColecoes,
        obterColecaoSelecionada: () => selectColecao.value
    };
}

export function registrarExtensaoUpload(inicializador) {
    if (typeof inicializador !== "function" || !secaoUpload) {
        return;
    }
    secaoUpload.hidden = false;
    inicializador(obterContextoUpload());
}

function inicializar() {
    if (!formulario) {
        return;
    }
    atualizarContador();
    campoPergunta.addEventListener("input", atualizarContador);
    campoPergunta.addEventListener("keydown", tratarAtalhoTeclado);
    formulario.addEventListener("submit", enviarPergunta);
    carregarColecoes();
}

inicializar();
