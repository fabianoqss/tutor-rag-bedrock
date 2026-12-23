import {
    ErroApi,
    consultarImportacaoAtual,
    enviarDocumento
} from "../api.js";
import { criarIcone } from "../componentes/icones.js";
import { estadoAplicacao, selecionarColecao } from "../estado.js";
import {
    formatarDataHora,
    preencherColecoes,
    renderizarErro
} from "../render.js";

const LIMITE_ARQUIVO_BYTES = 50 * 1024 * 1024;
const EXTENSOES_PERMITIDAS = [".pdf", ".md", ".txt"];
const INTERVALO_POLLING_MS = 5000;
const STATUS_FINAIS = new Set(["COMPLETE", "FAILED", "STOPPED"]);

const ROTULOS_STATUS = {
    STARTING: { texto: "Iniciando", classe: "andamento" },
    IN_PROGRESS: { texto: "Em andamento", classe: "andamento" },
    COMPLETE: { texto: "Concluída", classe: "sucesso" },
    FAILED: { texto: "Falhou", classe: "erro" },
    STOPPED: { texto: "Interrompida", classe: "neutro" }
};

function validarArquivoLocal(arquivo) {
    if (!arquivo) {
        return "Selecione um arquivo PDF, MD ou TXT para enviar.";
    }
    if (arquivo.size === 0) {
        return "O arquivo selecionado está vazio.";
    }
    if (arquivo.size > LIMITE_ARQUIVO_BYTES) {
        return "O arquivo ultrapassa o limite de 50 MB.";
    }
    const nomeMinusculo = String(arquivo.name || "").toLowerCase();
    const extensaoValida = EXTENSOES_PERMITIDAS.some((ext) => nomeMinusculo.endsWith(ext));
    if (!extensaoValida) {
        return "Formato não suportado. Envie arquivos PDF, MD ou TXT.";
    }
    return null;
}

function formatarTamanhoArquivo(bytes) {
    if (bytes < 1024) {
        return `${bytes} B`;
    }
    if (bytes < 1024 * 1024) {
        return `${(bytes / 1024).toFixed(1)} KB`;
    }
    return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function obterVisualStatus(status) {
    const chave = typeof status === "string" ? status.toUpperCase() : "";
    if (ROTULOS_STATUS[chave]) {
        return ROTULOS_STATUS[chave];
    }
    return { texto: status || "Desconhecido", classe: "neutro" };
}

export function montarPaginaDocumentos(container, contexto) {
    container.replaceChildren();

    let enviando = false;
    let ativo = true;
    let timerPolling = null;
    let arquivoSelecionado = null;
    let ultimaImportacaoEnviadaId = null;

    const cabecalho = document.createElement("section");
    cabecalho.className = "cabecalho-pagina";

    const titulo = document.createElement("h1");
    titulo.className = "titulo-principal";
    titulo.append(document.createTextNode("Enviar "));
    const destaque = document.createElement("span");
    destaque.className = "titulo-destaque";
    destaque.textContent = "Documentos";
    titulo.appendChild(destaque);

    const subtitulo = document.createElement("p");
    subtitulo.className = "subtitulo-pagina";
    subtitulo.textContent = "Envie arquivos PDF, MD ou TXT (até 50 MB) para uma coleção e acompanhe a sincronização na Knowledge Base.";

    cabecalho.append(titulo, subtitulo);

    const cartaoUpload = document.createElement("section");
    cartaoUpload.className = "cartao";
    cartaoUpload.setAttribute("aria-labelledby", "titulo-enviar-documento");

    const cartaoCabecalho = document.createElement("div");
    cartaoCabecalho.className = "cartao-cabecalho";

    const cartaoIcone = document.createElement("span");
    cartaoIcone.className = "cartao-icone";
    cartaoIcone.appendChild(criarIcone("upload"));

    const tituloCartao = document.createElement("h2");
    tituloCartao.id = "titulo-enviar-documento";
    tituloCartao.className = "cartao-titulo";
    tituloCartao.textContent = "Novo documento";

    cartaoCabecalho.append(cartaoIcone, tituloCartao);

    const formulario = document.createElement("form");
    formulario.id = "formulario-documento";
    formulario.className = "formulario";
    formulario.noValidate = true;

    const grupoColecao = document.createElement("div");
    grupoColecao.className = "campo";

    const labelColecao = document.createElement("label");
    labelColecao.htmlFor = "colecao-documento";
    labelColecao.textContent = "Coleção de destino";

    const seletorWrapper = document.createElement("div");
    seletorWrapper.className = "seletor-wrapper";

    const iconeBanco = document.createElement("span");
    iconeBanco.className = "seletor-icone-esquerda";
    iconeBanco.appendChild(criarIcone("banco"));

    const selectColecao = document.createElement("select");
    selectColecao.id = "colecao-documento";
    selectColecao.name = "colecao";
    selectColecao.required = true;

    const iconeSeta = document.createElement("span");
    iconeSeta.className = "seletor-icone-direita";
    iconeSeta.appendChild(criarIcone("setaBaixo"));

    seletorWrapper.append(iconeBanco, selectColecao, iconeSeta);
    grupoColecao.append(labelColecao, seletorWrapper);

    const grupoArquivo = document.createElement("div");
    grupoArquivo.className = "campo";

    const labelArquivo = document.createElement("label");
    labelArquivo.htmlFor = "arquivo-documento";
    labelArquivo.textContent = "Arquivo";

    const zonaArquivo = document.createElement("div");
    zonaArquivo.className = "zona-arquivo";

    const inputArquivo = document.createElement("input");
    inputArquivo.id = "arquivo-documento";
    inputArquivo.name = "arquivo";
    inputArquivo.type = "file";
    inputArquivo.accept = ".pdf,.md,.txt,application/pdf,text/markdown,text/plain";
    inputArquivo.required = true;

    const dicaUpload = document.createElement("p");
    dicaUpload.className = "dica-upload";
    dicaUpload.textContent = "Arraste um arquivo aqui ou selecione do computador (PDF, MD ou TXT até 50 MB).";

    const nomeArquivo = document.createElement("p");
    nomeArquivo.className = "nome-arquivo-selecionado";
    nomeArquivo.hidden = true;

    zonaArquivo.append(inputArquivo, dicaUpload, nomeArquivo);
    grupoArquivo.append(labelArquivo, zonaArquivo);

    const acoes = document.createElement("div");
    acoes.className = "acoes-formulario";

    const botaoEnviar = document.createElement("button");
    botaoEnviar.id = "botao-enviar-documento";
    botaoEnviar.type = "submit";
    botaoEnviar.className = "botao-primario";

    const textoBotaoEnviar = document.createElement("span");
    textoBotaoEnviar.textContent = "Enviar documento";
    botaoEnviar.append(criarIcone("upload"), textoBotaoEnviar);

    acoes.appendChild(botaoEnviar);
    formulario.append(grupoColecao, grupoArquivo, acoes);
    cartaoUpload.append(cartaoCabecalho, formulario);

    const secaoErro = document.createElement("section");
    secaoErro.className = "cartao cartao-erro";
    secaoErro.setAttribute("role", "alert");
    secaoErro.setAttribute("aria-live", "assertive");
    secaoErro.hidden = true;

    const secaoSucesso = document.createElement("section");
    secaoSucesso.className = "cartao-sucesso";
    secaoSucesso.setAttribute("aria-live", "polite");
    secaoSucesso.hidden = true;

    const cartaoImportacao = document.createElement("section");
    cartaoImportacao.className = "cartao";
    cartaoImportacao.setAttribute("aria-labelledby", "titulo-importacao");
    cartaoImportacao.setAttribute("aria-live", "polite");

    const topoImportacao = document.createElement("div");
    topoImportacao.className = "cabecalho-pagina-linha";

    const tituloImportacao = document.createElement("h2");
    tituloImportacao.id = "titulo-importacao";
    tituloImportacao.className = "cartao-titulo";
    tituloImportacao.textContent = "Status da importação";

    const botaoAtualizar = document.createElement("button");
    botaoAtualizar.type = "button";
    botaoAtualizar.className = "botao-secundario";
    botaoAtualizar.append(criarIcone("atualizar"), document.createTextNode("Atualizar"));

    topoImportacao.append(tituloImportacao, botaoAtualizar);

    const conteudoImportacao = document.createElement("div");
    conteudoImportacao.id = "conteudo-importacao";

    cartaoImportacao.append(topoImportacao, conteudoImportacao);
    container.append(cabecalho, cartaoUpload, secaoErro, secaoSucesso, cartaoImportacao);

    function cancelarPolling() {
        if (timerPolling !== null) {
            clearTimeout(timerPolling);
            timerPolling = null;
        }
    }

    function agendarPolling() {
        cancelarPolling();
        if (!ativo) {
            return;
        }
        timerPolling = setTimeout(() => {
            carregarImportacaoAtual(true);
        }, INTERVALO_POLLING_MS);
    }

    function ocultarMensagens() {
        secaoErro.hidden = true;
        secaoErro.replaceChildren();
        secaoSucesso.hidden = true;
        secaoSucesso.replaceChildren();
    }

    function atualizarArquivoSelecionado(arquivo) {
        arquivoSelecionado = arquivo || null;
        if (!arquivoSelecionado) {
            nomeArquivo.hidden = true;
            nomeArquivo.textContent = "";
            return;
        }
        nomeArquivo.textContent = `${arquivoSelecionado.name} (${formatarTamanhoArquivo(arquivoSelecionado.size)})`;
        nomeArquivo.hidden = false;
    }

    function atualizarControles() {
        const semColecoes = !estadoAplicacao.colecoesCarregadas;
        selectColecao.disabled = enviando || semColecoes;
        inputArquivo.disabled = enviando;
        botaoEnviar.disabled = enviando || semColecoes;
        textoBotaoEnviar.textContent = enviando ? "Enviando..." : "Enviar documento";
    }

    function sincronizarColecoes() {
        if (estadoAplicacao.erroColecoes) {
            preencherColecoes(selectColecao, []);
            renderizarErro(estadoAplicacao.erroColecoes, secaoErro, contexto.recarregarColecoes);
            atualizarControles();
            return;
        }
        preencherColecoes(selectColecao, estadoAplicacao.colecoes, estadoAplicacao.colecaoSelecionada);
        if (selectColecao.value) {
            selecionarColecao(selectColecao.value);
        }
        atualizarControles();
    }

    function criarMetrica(rotulo, valor) {
        const bloco = document.createElement("div");
        bloco.className = "bloco-metrica";

        const label = document.createElement("span");
        label.className = "metrica-rotulo";
        label.textContent = rotulo;

        const dado = document.createElement("span");
        dado.className = "metrica-valor";
        dado.textContent = String(valor);

        bloco.append(label, dado);
        return bloco;
    }

    function renderizarImportacao(importacao) {
        conteudoImportacao.replaceChildren();

        if (!importacao) {
            const vazio = document.createElement("p");
            vazio.className = "estado-vazio";
            vazio.textContent = "Nenhuma importação registrada ainda para esta fonte de dados.";
            conteudoImportacao.appendChild(vazio);
            return;
        }

        const visual = obterVisualStatus(importacao.status);
        const statusUpper = String(importacao.status || "").toUpperCase();
        const emAndamento = Boolean(statusUpper) && !STATUS_FINAIS.has(statusUpper);

        const resumo = document.createElement("div");
        resumo.className = "grade-metricas";

        const blocoStatus = document.createElement("div");
        blocoStatus.className = "bloco-metrica";

        const rotuloStatus = document.createElement("span");
        rotuloStatus.className = "metrica-rotulo";
        rotuloStatus.textContent = "Situação";

        const badge = document.createElement("span");
        badge.className = `badge-estado ${visual.classe}`;
        badge.textContent = `${visual.texto} (${importacao.status})`;

        blocoStatus.append(rotuloStatus, badge);

        resumo.append(
            blocoStatus,
            criarMetrica("ID da importação", importacao.id || "—"),
            criarMetrica("Iniciada em", formatarDataHora(importacao.iniciadaEm)),
            criarMetrica("Analisados", importacao.documentosAnalisados ?? 0),
            criarMetrica("Indexados", importacao.documentosIndexados ?? 0),
            criarMetrica("Com falha", importacao.documentosComFalha ?? 0)
        );

        conteudoImportacao.appendChild(resumo);

        if (ultimaImportacaoEnviadaId && importacao.id && importacao.id !== ultimaImportacaoEnviadaId) {
            const aviso = document.createElement("p");
            aviso.className = "dica-upload";
            aviso.textContent = `A importação mais recente exibida (${importacao.id}) difere do envio anterior (${ultimaImportacaoEnviadaId}).`;
            conteudoImportacao.appendChild(aviso);
        }

        if (emAndamento) {
            const notaPolling = document.createElement("p");
            notaPolling.className = "dica-upload";
            notaPolling.textContent = "Atualizando automaticamente a cada 5 segundos até a conclusão...";
            conteudoImportacao.appendChild(notaPolling);
        }
    }

    async function carregarImportacaoAtual(silencioso = false) {
        if (!ativo) {
            return;
        }
        if (!silencioso) {
            conteudoImportacao.replaceChildren();
            const carregando = document.createElement("div");
            carregando.className = "carregando";
            const spinner = document.createElement("span");
            spinner.className = "spinner";
            spinner.setAttribute("aria-hidden", "true");
            const texto = document.createElement("span");
            texto.textContent = "Consultando status da importação...";
            carregando.append(spinner, texto);
            conteudoImportacao.appendChild(carregando);
        }

        try {
            const atual = await consultarImportacaoAtual();
            if (!ativo) {
                return;
            }
            renderizarImportacao(atual);
            const statusUpper = atual && typeof atual.status === "string" ? atual.status.toUpperCase() : "";
            if (statusUpper && !STATUS_FINAIS.has(statusUpper)) {
                agendarPolling();
            } else {
                cancelarPolling();
            }
        } catch (erro) {
            if (!ativo) {
                return;
            }
            cancelarPolling();
            conteudoImportacao.replaceChildren();
            const caixaErroImportacao = document.createElement("div");
            caixaErroImportacao.className = "cartao-erro cartao";
            renderizarErro(erro, caixaErroImportacao, () => carregarImportacaoAtual(false));
            conteudoImportacao.appendChild(caixaErroImportacao);
        }
    }

    selectColecao.addEventListener("change", () => {
        selecionarColecao(selectColecao.value);
    });

    inputArquivo.addEventListener("change", () => {
        atualizarArquivoSelecionado(inputArquivo.files && inputArquivo.files[0]);
    });

    zonaArquivo.addEventListener("dragover", (evento) => {
        evento.preventDefault();
        zonaArquivo.classList.add("arrastando");
    });

    zonaArquivo.addEventListener("dragleave", () => {
        zonaArquivo.classList.remove("arrastando");
    });

    zonaArquivo.addEventListener("drop", (evento) => {
        evento.preventDefault();
        zonaArquivo.classList.remove("arrastando");
        if (enviando) {
            return;
        }
        const arquivos = evento.dataTransfer && evento.dataTransfer.files;
        if (arquivos && arquivos.length > 0) {
            atualizarArquivoSelecionado(arquivos[0]);
        }
    });

    botaoAtualizar.addEventListener("click", () => {
        carregarImportacaoAtual(false);
    });

    formulario.addEventListener("submit", async (evento) => {
        evento.preventDefault();
        if (enviando) {
            return;
        }

        ocultarMensagens();
        const colecao = selectColecao.value;
        const arquivo = arquivoSelecionado || (inputArquivo.files && inputArquivo.files[0]);

        if (!colecao) {
            renderizarErro(
                new ErroApi({
                    titulo: "Dados inválidos",
                    detalhe: "Selecione uma coleção de destino."
                }),
                secaoErro
            );
            return;
        }

        const erroArquivo = validarArquivoLocal(arquivo);
        if (erroArquivo) {
            renderizarErro(
                new ErroApi({
                    titulo: "Documento inválido",
                    detalhe: erroArquivo
                }),
                secaoErro
            );
            return;
        }

        enviando = true;
        atualizarControles();

        try {
            const resposta = await enviarDocumento(colecao, arquivo);
            if (!ativo) {
                return;
            }
            ultimaImportacaoEnviadaId = resposta && resposta.importacaoId ? resposta.importacaoId : null;
            secaoSucesso.textContent = `Documento "${resposta.documento}" enviado para a coleção "${resposta.colecao}". Importação iniciada (ID: ${resposta.importacaoId}).`;
            secaoSucesso.hidden = false;
            formulario.reset();
            preencherColecoes(selectColecao, estadoAplicacao.colecoes, colecao);
            atualizarArquivoSelecionado(null);
            await carregarImportacaoAtual(false);
            agendarPolling();
        } catch (erro) {
            if (!ativo) {
                return;
            }
            renderizarErro(erro, secaoErro);
            if (erro instanceof ErroApi && erro.status === 409) {
                carregarImportacaoAtual(true);
            }
        } finally {
            enviando = false;
            atualizarControles();
        }
    });

    sincronizarColecoes();
    carregarImportacaoAtual(false);

    return {
        atualizarColecoes: sincronizarColecoes,
        desmontar() {
            ativo = false;
            cancelarPolling();
        }
    };
}
