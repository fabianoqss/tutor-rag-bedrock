import { criarIcone } from "../componentes/icones.js";
import { estadoAplicacao } from "../estado.js";
import { formatarNomeModelo } from "../render.js";

function criarItemConfiguracao(rotulo, valorPrincipal, valorSecundario = "") {
    const bloco = document.createElement("div");
    bloco.className = "item-configuracao";

    const dt = document.createElement("dt");
    dt.textContent = rotulo;

    const dd = document.createElement("dd");
    dd.textContent = valorPrincipal;

    bloco.append(dt, dd);

    if (valorSecundario) {
        const codigo = document.createElement("dd");
        codigo.className = "config-codigo";
        codigo.textContent = valorSecundario;
        bloco.appendChild(codigo);
    }

    return bloco;
}

export function montarPaginaConfiguracoes(container) {
    container.replaceChildren();

    const cabecalho = document.createElement("section");
    cabecalho.className = "cabecalho-pagina";

    const titulo = document.createElement("h1");
    titulo.className = "titulo-principal";
    titulo.append(document.createTextNode("Configurações "));
    const destaque = document.createElement("span");
    destaque.className = "titulo-destaque";
    destaque.textContent = "Ativas";
    titulo.appendChild(destaque);

    const subtitulo = document.createElement("p");
    subtitulo.className = "subtitulo-pagina";
    subtitulo.textContent = "Parâmetros somente leitura carregados diretamente do backend da aplicação.";

    cabecalho.append(titulo, subtitulo);

    const cartao = document.createElement("section");
    cartao.className = "cartao";
    cartao.setAttribute("aria-labelledby", "titulo-parametros");

    const cartaoCabecalho = document.createElement("div");
    cartaoCabecalho.className = "cartao-cabecalho";

    const icone = document.createElement("span");
    icone.className = "cartao-icone";
    icone.appendChild(criarIcone("configuracoes"));

    const tituloCartao = document.createElement("h2");
    tituloCartao.id = "titulo-parametros";
    tituloCartao.className = "cartao-titulo";
    tituloCartao.textContent = "Parâmetros do Tutor RAG Bedrock";

    cartaoCabecalho.append(icone, tituloCartao);

    const lista = document.createElement("dl");
    lista.className = "lista-configuracao";

    cartao.append(cartaoCabecalho, lista);

    const nota = document.createElement("p");
    nota.className = "subtitulo-pagina";
    nota.textContent = "Para alterar o modelo, topK ou score mínimo, ajuste as variáveis de ambiente ou application.yml e reinicie a aplicação.";

    container.append(cabecalho, cartao, nota);

    function renderizarConfiguracao() {
        lista.replaceChildren();
        const config = estadoAplicacao.configuracao;

        if (!config) {
            lista.appendChild(criarItemConfiguracao("Configuração", "Carregando..."));
            return;
        }

        const nomeModelo = formatarNomeModelo(config.modelo);
        const mostrarCodigo = nomeModelo !== config.modelo ? config.modelo : "";

        const textoStatus = estadoAplicacao.conectado === null
            ? "Verificando..."
            : estadoAplicacao.conectado
                ? "Conectado"
                : "Indisponível";

        lista.append(
            criarItemConfiguracao("Modelo de IA (Bedrock Converse)", nomeModelo, mostrarCodigo),
            criarItemConfiguracao("Trechos por busca (topK)", String(config.topK)),
            criarItemConfiguracao("Score mínimo de relevância", String(config.scoreMinimo)),
            criarItemConfiguracao("Status do backend", textoStatus)
        );
    }

    renderizarConfiguracao();

    return {
        atualizarConfiguracao: renderizarConfiguracao,
        atualizarSaude: renderizarConfiguracao
    };
}
