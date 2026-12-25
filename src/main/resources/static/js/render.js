const PADRAO_INLINE = /(`[^`\n]+`|\*\*[^*\n]+\*\*|\[[^\]\n]+\]\(([^)\s]+)\))/g;

function formatarLinkComoTexto(rotulo, url) {
    const segura = /^https?:\/\//i.test(url);
    return segura ? `${rotulo} (${url})` : rotulo;
}

function adicionarInline(texto, destino, documento) {
    let ultimoIndice = 0;

    for (const correspondencia of texto.matchAll(PADRAO_INLINE)) {
        const inicio = correspondencia.index;
        if (inicio > ultimoIndice) {
            destino.appendChild(documento.createTextNode(texto.slice(ultimoIndice, inicio)));
        }

        const trecho = correspondencia[0];
        if (trecho.startsWith("`") && trecho.endsWith("`")) {
            const codigo = documento.createElement("code");
            codigo.textContent = trecho.slice(1, -1);
            destino.appendChild(codigo);
        } else if (trecho.startsWith("**") && trecho.endsWith("**")) {
            const negrito = documento.createElement("strong");
            adicionarInline(trecho.slice(2, -2), negrito, documento);
            destino.appendChild(negrito);
        } else if (trecho.startsWith("[")) {
            const fimRotulo = trecho.indexOf("](");
            const rotulo = trecho.slice(1, fimRotulo);
            const url = correspondencia[2] || "";
            destino.appendChild(documento.createTextNode(formatarLinkComoTexto(rotulo, url)));
        } else {
            destino.appendChild(documento.createTextNode(trecho));
        }

        ultimoIndice = inicio + trecho.length;
    }

    if (ultimoIndice < texto.length) {
        destino.appendChild(documento.createTextNode(texto.slice(ultimoIndice)));
    }
}

function obterIndentacao(linha) {
    let largura = 0;
    for (const caractere of linha) {
        if (caractere === " ") {
            largura += 1;
        } else if (caractere === "\t") {
            largura += 2;
        } else {
            break;
        }
    }
    return largura;
}

function analisarItemNaoOrdenado(linha) {
    const correspondencia = linha.match(/^(\s*)[-*]\s+(.+)$/);
    if (!correspondencia) {
        return null;
    }
    return {
        indentacao: obterIndentacao(correspondencia[1]),
        conteudo: correspondencia[2]
    };
}

function analisarItemOrdenado(linha) {
    const correspondencia = linha.match(/^(\s*)(\d+)\.\s+(.+)$/);
    if (!correspondencia) {
        return null;
    }
    return {
        indentacao: obterIndentacao(correspondencia[1]),
        numero: Number.parseInt(correspondencia[2], 10),
        conteudo: correspondencia[3]
    };
}

function ehCabecalho(linha) {
    return /^#{1,6}\s+/.test(linha);
}

function ehItemListaNaoOrdenada(linha) {
    return analisarItemNaoOrdenado(linha) !== null;
}

function ehItemListaOrdenada(linha) {
    return analisarItemOrdenado(linha) !== null;
}

function ehAberturaBlocoCodigo(linha) {
    return /^\s*```/.test(linha);
}

function pularLinhasVazias(linhas, indice) {
    let cursor = indice;
    while (cursor < linhas.length && !linhas[cursor].trim()) {
        cursor += 1;
    }
    return cursor;
}

function existeProximoItemOrdenadoNoMesmoNivel(linhas, indiceInicio, indentacaoBase) {
    let cursor = indiceInicio;
    while (cursor < linhas.length) {
        if (!linhas[cursor].trim()) {
            cursor += 1;
            continue;
        }
        if (ehItemListaNaoOrdenada(linhas[cursor])) {
            cursor += 1;
            continue;
        }
        const proximoOrdenado = analisarItemOrdenado(linhas[cursor]);
        return proximoOrdenado !== null && proximoOrdenado.indentacao <= indentacaoBase;
    }
    return false;
}

function consumirListaOrdenada(linhas, indiceInicial, documento) {
    const primeiro = analisarItemOrdenado(linhas[indiceInicial]);
    const indentacaoBase = primeiro.indentacao;
    const lista = documento.createElement("ol");
    if (primeiro.numero !== 1) {
        lista.setAttribute("start", String(primeiro.numero));
    }

    let indice = indiceInicial;
    let ultimoItem = null;

    while (indice < linhas.length) {
        const linhaAtual = linhas[indice];

        if (!linhaAtual.trim()) {
            const proximoIndice = pularLinhasVazias(linhas, indice);
            if (proximoIndice >= linhas.length) {
                break;
            }
            const proximoOrdenado = analisarItemOrdenado(linhas[proximoIndice]);
            if (proximoOrdenado && proximoOrdenado.indentacao <= indentacaoBase) {
                indice = proximoIndice;
                continue;
            }
            const proximoNaoOrdenado = analisarItemNaoOrdenado(linhas[proximoIndice]);
            if (
                ultimoItem &&
                proximoNaoOrdenado &&
                (proximoNaoOrdenado.indentacao > indentacaoBase ||
                    existeProximoItemOrdenadoNoMesmoNivel(linhas, proximoIndice, indentacaoBase))
            ) {
                indice = proximoIndice;
                continue;
            }
            break;
        }

        const itemOrdenado = analisarItemOrdenado(linhaAtual);
        if (itemOrdenado && itemOrdenado.indentacao <= indentacaoBase) {
            const item = documento.createElement("li");
            adicionarInline(itemOrdenado.conteudo, item, documento);
            lista.appendChild(item);
            ultimoItem = item;
            indice += 1;
            continue;
        }

        const itemNaoOrdenado = analisarItemNaoOrdenado(linhaAtual);
        if (
            ultimoItem &&
            itemNaoOrdenado &&
            (itemNaoOrdenado.indentacao > indentacaoBase ||
                existeProximoItemOrdenadoNoMesmoNivel(linhas, indice, indentacaoBase))
        ) {
            const sublista = documento.createElement("ul");
            while (indice < linhas.length) {
                const subItem = analisarItemNaoOrdenado(linhas[indice]);
                if (!subItem) {
                    break;
                }
                if (
                    subItem.indentacao <= indentacaoBase &&
                    !existeProximoItemOrdenadoNoMesmoNivel(linhas, indice, indentacaoBase)
                ) {
                    break;
                }
                const liSub = documento.createElement("li");
                adicionarInline(subItem.conteudo, liSub, documento);
                sublista.appendChild(liSub);
                indice += 1;
            }
            if (sublista.childNodes && sublista.childNodes.length === 0) {
                break;
            }
            ultimoItem.appendChild(sublista);
            continue;
        }

        break;
    }

    return { elemento: lista, proximoIndice: indice };
}

export function renderizarMarkdownSeguro(texto, container, documento = document) {
    container.replaceChildren();
    if (typeof texto !== "string" || !texto.trim()) {
        return;
    }

    const linhas = texto.replace(/\r\n?/g, "\n").split("\n");
    let indice = 0;

    while (indice < linhas.length) {
        const linhaAtual = linhas[indice];

        if (!linhaAtual.trim()) {
            indice += 1;
            continue;
        }

        if (ehAberturaBlocoCodigo(linhaAtual)) {
            const linhasCodigo = [];
            indice += 1;
            while (indice < linhas.length && !ehAberturaBlocoCodigo(linhas[indice])) {
                linhasCodigo.push(linhas[indice]);
                indice += 1;
            }
            if (indice < linhas.length) {
                indice += 1;
            }
            const pre = documento.createElement("pre");
            const code = documento.createElement("code");
            code.textContent = linhasCodigo.join("\n");
            pre.appendChild(code);
            container.appendChild(pre);
            continue;
        }

        if (ehCabecalho(linhaAtual)) {
            const nivel = linhaAtual.match(/^(#+)/)[1].length;
            const tag = nivel <= 2 ? "h3" : "h4";
            const titulo = documento.createElement(tag);
            adicionarInline(linhaAtual.replace(/^#{1,6}\s+/, ""), titulo, documento);
            container.appendChild(titulo);
            indice += 1;
            continue;
        }

        if (ehItemListaNaoOrdenada(linhaAtual)) {
            const lista = documento.createElement("ul");
            while (indice < linhas.length) {
                const itemNaoOrdenado = analisarItemNaoOrdenado(linhas[indice]);
                if (!itemNaoOrdenado) {
                    break;
                }
                const item = documento.createElement("li");
                adicionarInline(itemNaoOrdenado.conteudo, item, documento);
                lista.appendChild(item);
                indice += 1;
            }
            container.appendChild(lista);
            continue;
        }

        if (ehItemListaOrdenada(linhaAtual)) {
            const resultado = consumirListaOrdenada(linhas, indice, documento);
            container.appendChild(resultado.elemento);
            indice = resultado.proximoIndice;
            continue;
        }

        const linhasParagrafo = [];
        while (
            indice < linhas.length &&
            linhas[indice].trim() &&
            !ehAberturaBlocoCodigo(linhas[indice]) &&
            !ehCabecalho(linhas[indice]) &&
            !ehItemListaNaoOrdenada(linhas[indice]) &&
            !ehItemListaOrdenada(linhas[indice])
        ) {
            linhasParagrafo.push(linhas[indice]);
            indice += 1;
        }

        const paragrafo = documento.createElement("p");
        linhasParagrafo.forEach((linha, posicao) => {
            if (posicao > 0) {
                paragrafo.appendChild(documento.createElement("br"));
            }
            adicionarInline(linha, paragrafo, documento);
        });
        container.appendChild(paragrafo);
    }
}

export function formatarFonte(fonte) {
    if (!fonte || typeof fonte.documento !== "string") {
        return "";
    }
    if (fonte.pagina !== null && fonte.pagina !== undefined) {
        return `${fonte.documento}, p. ${fonte.pagina}`;
    }
    return fonte.documento;
}

export function renderizarFontes({ fontes, bloqueada }, listaElement, avisoSemFontesElement, documento = document) {
    listaElement.replaceChildren();
    avisoSemFontesElement.textContent = bloqueada
        ? "Bloqueada pelas políticas de uso"
        : "Esta resposta não veio dos documentos desta coleção.";
    const fontesValidas = !bloqueada && Array.isArray(fontes)
        ? fontes.map(formatarFonte).filter((texto) => texto.length > 0)
        : [];

    if (fontesValidas.length === 0) {
        listaElement.hidden = true;
        avisoSemFontesElement.hidden = false;
        return;
    }

    avisoSemFontesElement.hidden = true;
    listaElement.hidden = false;

    for (const textoFonte of fontesValidas) {
        const item = documento.createElement("li");
        item.textContent = textoFonte;
        listaElement.appendChild(item);
    }
}

export function renderizarErro(erro, container, aoTentarNovamente = null, documento = document) {
    container.replaceChildren();

    const titulo = documento.createElement("h2");
    titulo.className = "titulo-erro";
    titulo.textContent = erro && erro.titulo ? erro.titulo : "Erro na requisição";
    container.appendChild(titulo);

    if (erro && erro.detalhe) {
        const detalhe = documento.createElement("p");
        detalhe.className = "detalhe-erro";
        detalhe.textContent = erro.detalhe;
        container.appendChild(detalhe);
    }

    if (erro && Array.isArray(erro.erros) && erro.erros.length > 0) {
        const lista = documento.createElement("ul");
        lista.className = "lista-erros";
        for (const itemErro of erro.erros) {
            const item = documento.createElement("li");
            item.textContent = `${itemErro.campo}: ${itemErro.mensagem}`;
            lista.appendChild(item);
        }
        container.appendChild(lista);
    }

    if (typeof aoTentarNovamente === "function") {
        const acoes = documento.createElement("div");
        acoes.className = "acoes-erro";
        const botao = documento.createElement("button");
        botao.type = "button";
        botao.className = "botao-secundario";
        botao.textContent = "Tentar novamente";
        botao.addEventListener("click", aoTentarNovamente);
        acoes.appendChild(botao);
        container.appendChild(acoes);
    }

    container.hidden = false;
}

export function preencherColecoes(selectElement, colecoes, selecionada = "", documento = document) {
    selectElement.replaceChildren();

    if (!Array.isArray(colecoes) || colecoes.length === 0) {
        const opcaoVazia = documento.createElement("option");
        opcaoVazia.value = "";
        opcaoVazia.textContent = "Nenhuma coleção disponível";
        selectElement.appendChild(opcaoVazia);
        selectElement.disabled = true;
        return false;
    }

    for (const colecao of colecoes) {
        const opcao = documento.createElement("option");
        opcao.value = colecao;
        opcao.textContent = colecao;
        selectElement.appendChild(opcao);
    }

    if (selecionada && colecoes.includes(selecionada)) {
        selectElement.value = selecionada;
    } else {
        selectElement.value = colecoes[0];
    }

    selectElement.disabled = false;
    return true;
}

export function formatarNomeModelo(idModelo) {
    if (typeof idModelo !== "string" || !idModelo.trim()) {
        return "Indisponível";
    }
    const semPrefixo = idModelo.replace(/^(us|eu|ap|global)\./i, "");
    const semVersao = semPrefixo.replace(/-v\d+:\d+$/i, "").replace(/:\d+$/, "");
    const partes = semVersao.split(".");
    if (partes.length === 2) {
        const provedor = capitalizarSegmento(partes[0]);
        const nome = partes[1].split("-").map(capitalizarSegmento).join(" ");
        return `${provedor} ${nome}`;
    }
    return idModelo;
}

function capitalizarSegmento(texto) {
    if (!texto) {
        return "";
    }
    return texto.charAt(0).toUpperCase() + texto.slice(1);
}

export function formatarDataHora(isoString) {
    if (typeof isoString !== "string" || !isoString) {
        return "—";
    }
    const data = new Date(isoString);
    if (Number.isNaN(data.getTime())) {
        return isoString;
    }
    return data.toLocaleString("pt-BR", {
        day: "2-digit",
        month: "2-digit",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit"
    });
}
