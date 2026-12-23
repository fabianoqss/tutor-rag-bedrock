export class ErroApi extends Error {
    constructor({ titulo, detalhe = "", erros = [], status = 0 }) {
        super(detalhe || titulo);
        this.name = "ErroApi";
        this.titulo = titulo;
        this.detalhe = detalhe;
        this.erros = Array.isArray(erros) ? erros : [];
        this.status = status;
    }
}

async function extrairErro(resposta) {
    try {
        const dados = await resposta.json();
        if (dados && typeof dados === "object") {
            const titulo = typeof dados.title === "string" && dados.title.trim()
                ? dados.title
                : `Erro na requisição (HTTP ${resposta.status})`;
            const detalhe = typeof dados.detail === "string" ? dados.detail : "";
            const erros = Array.isArray(dados.erros)
                ? dados.erros.filter((item) => item && typeof item.campo === "string" && typeof item.mensagem === "string")
                : [];
            return new ErroApi({ titulo, detalhe, erros, status: resposta.status });
        }
    } catch {
    }

    return new ErroApi({
        titulo: `Erro na requisição (HTTP ${resposta.status})`,
        detalhe: "O servidor retornou um erro inesperado.",
        status: resposta.status
    });
}

async function executarRequisicao(url, opcoes, aceitarSemConteudo = false) {
    let resposta;
    try {
        resposta = await fetch(url, opcoes);
    } catch {
        throw new ErroApi({
            titulo: "Erro de conexão",
            detalhe: "Não foi possível conectar ao servidor. Verifique se a aplicação está em execução."
        });
    }

    if (aceitarSemConteudo && resposta.status === 204) {
        return null;
    }

    if (!resposta.ok) {
        throw await extrairErro(resposta);
    }

    try {
        return await resposta.json();
    } catch {
        throw new ErroApi({
            titulo: "Resposta inválida",
            detalhe: "O servidor retornou uma resposta que não pôde ser interpretada.",
            status: resposta.status
        });
    }
}

export async function listarColecoes() {
    const dados = await executarRequisicao("/tutor/colecoes", {
        method: "GET",
        headers: {
            Accept: "application/json"
        }
    });

    if (!Array.isArray(dados)) {
        throw new ErroApi({
            titulo: "Resposta inválida",
            detalhe: "A lista de coleções retornada pelo servidor tem formato inesperado."
        });
    }

    return dados.filter((item) => typeof item === "string");
}

export async function perguntar(pergunta, colecao) {
    return executarRequisicao("/tutor/perguntas", {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
            Accept: "application/json"
        },
        body: JSON.stringify({ pergunta, colecao })
    });
}

export async function consultarConfiguracao() {
    return executarRequisicao("/tutor/configuracao", {
        method: "GET",
        headers: {
            Accept: "application/json"
        }
    });
}

export async function consultarSaude() {
    try {
        const resposta = await fetch("/actuator/health", {
            method: "GET",
            headers: {
                Accept: "application/json"
            }
        });
        const dados = await resposta.json().catch(() => null);
        return Boolean(resposta.ok && dados && dados.status === "UP");
    } catch {
        return false;
    }
}

export async function enviarDocumento(colecao, arquivo) {
    const formulario = new FormData();
    formulario.append("arquivo", arquivo);

    return executarRequisicao(`/tutor/colecoes/${encodeURIComponent(colecao)}/documentos`, {
        method: "POST",
        headers: {
            Accept: "application/json"
        },
        body: formulario
    });
}

export async function consultarImportacaoAtual() {
    return executarRequisicao("/tutor/importacoes/atual", {
        method: "GET",
        headers: {
            Accept: "application/json"
        }
    }, true);
}
