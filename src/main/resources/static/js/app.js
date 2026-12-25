import {
    consultarConfiguracao,
    consultarSaude,
    listarColecoes
} from "./api.js";
import { criarControladorNavegacao } from "./componentes/navegacao.js";
import { definirColecoes, estadoAplicacao } from "./estado.js";
import { montarPaginaColecoes } from "./paginas/pagina-colecoes.js";
import { montarPaginaConfiguracoes } from "./paginas/pagina-configuracoes.js";
import { montarPaginaDocumentos } from "./paginas/pagina-documentos.js";
import { montarPaginaHistorico } from "./paginas/pagina-historico.js";
import { montarPaginaPergunta } from "./paginas/pagina-pergunta.js";
import { formatarNomeModelo } from "./render.js";

const ROTA_PADRAO = "/pergunta";

const ROTAS = [
    {
        caminho: "/pergunta",
        titulo: "Nova Pergunta",
        icone: "chat",
        montar: montarPaginaPergunta
    },
    {
        caminho: "/colecoes",
        titulo: "Minhas Coleções",
        icone: "pasta",
        comBadge: true,
        montar: montarPaginaColecoes
    },
    {
        caminho: "/historico",
        titulo: "Histórico de Perguntas",
        icone: "historico",
        montar: montarPaginaHistorico
    },
    {
        caminho: "/documentos",
        titulo: "Documentos",
        icone: "documento",
        montar: montarPaginaDocumentos
    },
    {
        caminho: "/configuracoes",
        titulo: "Configurações",
        icone: "configuracoes",
        montar: montarPaginaConfiguracoes
    }
];

const conteudoPrincipal = document.getElementById("conteudo-principal");
const statusModelo = document.getElementById("status-modelo");
const statusConexao = document.getElementById("status-conexao");
const statusIndicador = document.getElementById("status-indicador");
const statusTexto = document.getElementById("status-texto");
const badgeModeloTopo = document.getElementById("badge-modelo-topo");
const textoModeloTopo = document.getElementById("texto-modelo-topo");

let controladorNavegacao = null;
let paginaAtiva = null;

function obterRotaDoHash() {
    const hash = window.location.hash.replace(/^#/, "");
    const encontrada = ROTAS.find((rota) => rota.caminho === hash);
    return encontrada || ROTAS[0];
}

function navegar(caminho) {
    const destino = `#${caminho}`;
    if (window.location.hash === destino) {
        renderizarRotaAtual();
        return;
    }
    window.location.hash = destino;
}

function atualizarIndicadorModelo() {
    const modeloId = estadoAplicacao.configuracao && estadoAplicacao.configuracao.modelo;
    if (!modeloId) {
        statusModelo.textContent = "Indisponível";
        textoModeloTopo.textContent = "AWS Bedrock";
        badgeModeloTopo.removeAttribute("title");
        return;
    }

    const nomeLegivel = formatarNomeModelo(modeloId);
    statusModelo.textContent = nomeLegivel;
    statusModelo.title = modeloId;
    textoModeloTopo.textContent = `AWS Bedrock · ${nomeLegivel}`;
    badgeModeloTopo.title = modeloId;
}

function atualizarIndicadorSaude() {
    statusIndicador.classList.remove("conectado", "indisponivel");
    statusConexao.classList.remove("conectado", "indisponivel");

    if (estadoAplicacao.conectado === true) {
        statusIndicador.classList.add("conectado");
        statusConexao.classList.add("conectado");
        statusTexto.textContent = "Conectado";
        return;
    }

    if (estadoAplicacao.conectado === false) {
        statusIndicador.classList.add("indisponivel");
        statusConexao.classList.add("indisponivel");
        statusTexto.textContent = "Indisponível";
        return;
    }

    statusTexto.textContent = "Verificando...";
}

async function recarregarColecoes() {
    estadoAplicacao.erroColecoes = null;
    try {
        const colecoes = await listarColecoes();
        definirColecoes(colecoes);
        controladorNavegacao.atualizarBadge("/colecoes", colecoes.length);
    } catch (erro) {
        definirColecoes([]);
        estadoAplicacao.erroColecoes = erro;
        controladorNavegacao.atualizarBadge("/colecoes", null);
    }

    if (paginaAtiva && typeof paginaAtiva.atualizarColecoes === "function") {
        paginaAtiva.atualizarColecoes();
    }
}

async function carregarConfiguracaoInicial() {
    try {
        estadoAplicacao.configuracao = await consultarConfiguracao();
    } catch {
        estadoAplicacao.configuracao = null;
    }
    atualizarIndicadorModelo();
    if (paginaAtiva && typeof paginaAtiva.atualizarConfiguracao === "function") {
        paginaAtiva.atualizarConfiguracao();
    }
}

async function carregarSaudeInicial() {
    estadoAplicacao.conectado = await consultarSaude();
    atualizarIndicadorSaude();
    if (paginaAtiva && typeof paginaAtiva.atualizarSaude === "function") {
        paginaAtiva.atualizarSaude();
    }
}

function renderizarRotaAtual() {
    if (paginaAtiva && typeof paginaAtiva.desmontar === "function") {
        paginaAtiva.desmontar();
    }

    const rota = obterRotaDoHash();
    controladorNavegacao.atualizarRotaAtiva(rota);
    document.title = `${rota.titulo} — Tutor RAG Bedrock`;

    paginaAtiva = rota.montar(conteudoPrincipal, {
        navegar,
        recarregarColecoes
    });
}

function inicializar() {
    if (!conteudoPrincipal) {
        return;
    }

    controladorNavegacao = criarControladorNavegacao(ROTAS);
    window.addEventListener("hashchange", renderizarRotaAtual);

    if (!window.location.hash) {
        window.history.replaceState(null, "", `#${ROTA_PADRAO}`);
    }

    renderizarRotaAtual();
    recarregarColecoes();
    carregarConfiguracaoInicial();
    carregarSaudeInicial();
}

inicializar();
