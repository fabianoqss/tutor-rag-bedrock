import test from "node:test";
import assert from "node:assert/strict";
import { renderizarFontes, renderizarMarkdownSeguro } from "../../main/resources/static/js/render.js";

function criarElemento(tag) {
    const atributos = new Map();
    const filhos = [];
    return {
        tagName: tag.toUpperCase(),
        children: filhos,
        childNodes: filhos,
        textContent: "",
        setAttribute(chave, valor) {
            atributos.set(chave, String(valor));
        },
        getAttribute(chave) {
            return atributos.has(chave) ? atributos.get(chave) : null;
        },
        appendChild(no) {
            filhos.push(no);
            return no;
        },
        replaceChildren(...nos) {
            filhos.splice(0, filhos.length, ...nos);
        }
    };
}

function criarDocumentoFalso() {
    return {
        createElement: criarElemento,
        createTextNode(texto) {
            return { nodeType: 3, textContent: String(texto) };
        }
    };
}

function extrairTexto(no) {
    if (no.nodeType === 3) {
        return no.textContent;
    }
    if (no.children.length === 0) {
        return no.textContent;
    }
    return no.children.map(extrairTexto).join("");
}

test("deve manter uma unica lista ordenada quando itens numerados tem sub-bullets indentados", () => {
    const documento = criarDocumentoFalso();
    const container = criarElemento("div");
    const markdown = [
        "Para criar um projeto, siga estes passos:",
        "",
        "1. Acesse o Spring Initializr:",
        "   - Vá para [start.spring.io](https://start.spring.io).",
        "2. Configure seu Projeto:",
        "   - Project Type: Maven",
        "   - Language: Java",
        "3. Adicione as Dependências:",
        "   - Spring Web"
    ].join("\n");

    renderizarMarkdownSeguro(markdown, container, documento);

    assert.equal(container.children.length, 2);
    assert.equal(container.children[0].tagName, "P");

    const listaOrdenada = container.children[1];
    assert.equal(listaOrdenada.tagName, "OL");
    assert.equal(listaOrdenada.getAttribute("start"), null);
    assert.equal(listaOrdenada.children.length, 3);

    const primeiroItem = listaOrdenada.children[0];
    assert.equal(primeiroItem.tagName, "LI");
    const sublistaPrimeiro = primeiroItem.children.find((no) => no.tagName === "UL");
    assert.ok(sublistaPrimeiro);
    assert.equal(sublistaPrimeiro.children.length, 1);
    assert.equal(extrairTexto(sublistaPrimeiro.children[0]), "Vá para start.spring.io (https://start.spring.io).");

    const segundoItem = listaOrdenada.children[1];
    const sublistaSegundo = segundoItem.children.find((no) => no.tagName === "UL");
    assert.ok(sublistaSegundo);
    assert.equal(sublistaSegundo.children.length, 2);

    const terceiroItem = listaOrdenada.children[2];
    const sublistaTerceiro = terceiroItem.children.find((no) => no.tagName === "UL");
    assert.ok(sublistaTerceiro);
    assert.equal(sublistaTerceiro.children.length, 1);
});

test("deve manter uma unica lista ordenada mesmo com sub-bullets sem indentacao entre itens numerados", () => {
    const documento = criarDocumentoFalso();
    const container = criarElemento("div");
    const markdown = [
        "1. Acesse o Spring Initializr:",
        "- Vá para [start.spring.io](https://start.spring.io).",
        "",
        "2. Configure seu Projeto:",
        "- Project Type: Maven",
        "",
        "3. Finalize:"
    ].join("\n");

    renderizarMarkdownSeguro(markdown, container, documento);

    assert.equal(container.children.length, 1);
    const listaOrdenada = container.children[0];
    assert.equal(listaOrdenada.tagName, "OL");
    assert.equal(listaOrdenada.children.length, 3);
    assert.equal(listaOrdenada.children[0].children.some((no) => no.tagName === "UL"), true);
    assert.equal(listaOrdenada.children[1].children.some((no) => no.tagName === "UL"), true);
});

test("deve respeitar o numero inicial no atributo start da lista ordenada", () => {
    const documento = criarDocumentoFalso();
    const container = criarElemento("div");
    const markdown = [
        "3. Terceiro passo",
        "   - Detalhe do terceiro",
        "4. Quarto passo"
    ].join("\n");

    renderizarMarkdownSeguro(markdown, container, documento);

    assert.equal(container.children.length, 1);
    const listaOrdenada = container.children[0];
    assert.equal(listaOrdenada.tagName, "OL");
    assert.equal(listaOrdenada.getAttribute("start"), "3");
    assert.equal(listaOrdenada.children.length, 2);
});

test("deve separar lista nao ordenada independente apos lista ordenada sem continuacao", () => {
    const documento = criarDocumentoFalso();
    const container = criarElemento("div");
    const markdown = [
        "1. Primeiro",
        "2. Segundo",
        "",
        "- Observação independente A",
        "- Observação independente B"
    ].join("\n");

    renderizarMarkdownSeguro(markdown, container, documento);

    assert.equal(container.children.length, 2);
    assert.equal(container.children[0].tagName, "OL");
    assert.equal(container.children[0].children.length, 2);
    assert.equal(container.children[1].tagName, "UL");
    assert.equal(container.children[1].children.length, 2);
});

test("deve neutralizar tags HTML e links maliciosos dentro de listas aninhadas", () => {
    const documento = criarDocumentoFalso();
    const container = criarElemento("div");
    const markdown = [
        "1. Passo com **negrito** e <script>alert(1)</script>",
        "   - Sub-item com [clique](javascript:alert(1)) e `codigo`"
    ].join("\n");

    renderizarMarkdownSeguro(markdown, container, documento);

    const ol = container.children[0];
    const ul = ol.children[0].children.find((no) => no.tagName === "UL");
    assert.ok(ul);
    assert.equal(extrairTexto(ol.children[0]).includes("<script>alert(1)</script>"), true);
    assert.equal(extrairTexto(ul.children[0]).includes("javascript:"), false);
    assert.equal(ul.children[0].children.some((no) => no.tagName === "A"), false);
    assert.equal(ul.children[0].children.some((no) => no.tagName === "CODE"), true);
});

test("distingue bloqueio de ausência de fontes e limpa o aviso anterior", () => {
    const documento = criarDocumentoFalso();
    const lista = criarElemento("ul");
    const aviso = criarElemento("p");
    const fontes = [{ documento: "livro.pdf", pagina: 2 }];

    renderizarFontes({ fontes, bloqueada: false }, lista, aviso, documento);
    assert.equal(lista.children.length, 1);
    renderizarFontes({ fontes, bloqueada: true }, lista, aviso, documento);
    assert.equal(lista.children.length, 0);
    assert.equal(aviso.hidden, false);
    assert.equal(aviso.textContent, "Bloqueada pelas políticas de uso");
    renderizarFontes({ fontes: [] }, lista, aviso, documento);
    assert.equal(aviso.textContent, "Esta resposta não veio dos documentos desta coleção.");
});
