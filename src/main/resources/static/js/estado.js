const CHAVE_HISTORICO = "tutor-rag.historico-perguntas.v1";
const LIMITE_HISTORICO = 50;

export const estadoAplicacao = {
    colecoes: [],
    colecoesCarregadas: false,
    erroColecoes: null,
    colecaoSelecionada: "",
    rascunhoPergunta: "",
    configuracao: null,
    conectado: null
};

export function definirColecoes(colecoes) {
    estadoAplicacao.colecoes = Array.isArray(colecoes) ? [...colecoes] : [];
    estadoAplicacao.colecoesCarregadas = estadoAplicacao.colecoes.length > 0;
    estadoAplicacao.erroColecoes = null;

    if (estadoAplicacao.colecoes.length === 0) {
        estadoAplicacao.colecaoSelecionada = "";
        return;
    }

    if (!estadoAplicacao.colecoes.includes(estadoAplicacao.colecaoSelecionada)) {
        estadoAplicacao.colecaoSelecionada = estadoAplicacao.colecoes[0];
    }
}

export function selecionarColecao(colecao) {
    if (typeof colecao === "string" && estadoAplicacao.colecoes.includes(colecao)) {
        estadoAplicacao.colecaoSelecionada = colecao;
    }
}

export function lerHistorico(armazenamento = globalThis.localStorage) {
    if (!armazenamento) {
        return [];
    }
    try {
        const bruto = armazenamento.getItem(CHAVE_HISTORICO);
        if (!bruto) {
            return [];
        }
        const itens = JSON.parse(bruto);
        if (!Array.isArray(itens)) {
            return [];
        }
        return itens
            .filter((item) => item && typeof item.pergunta === "string" && typeof item.colecao === "string" && typeof item.data === "string")
            .slice(0, LIMITE_HISTORICO);
    } catch {
        return [];
    }
}

export function registrarNoHistorico(pergunta, colecao, armazenamento = globalThis.localStorage) {
    if (!armazenamento || typeof pergunta !== "string" || !pergunta.trim() || typeof colecao !== "string" || !colecao) {
        return [];
    }
    const atual = lerHistorico(armazenamento);
    const novoItem = {
        pergunta: pergunta.trim(),
        colecao,
        data: new Date().toISOString()
    };
    const atualizado = [novoItem, ...atual].slice(0, LIMITE_HISTORICO);
    try {
        armazenamento.setItem(CHAVE_HISTORICO, JSON.stringify(atualizado));
    } catch {
    }
    return atualizado;
}

export function limparHistorico(armazenamento = globalThis.localStorage) {
    if (!armazenamento) {
        return;
    }
    try {
        armazenamento.removeItem(CHAVE_HISTORICO);
    } catch {
    }
}
