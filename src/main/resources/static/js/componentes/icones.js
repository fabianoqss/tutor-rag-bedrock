const SVG_NS = "http://www.w3.org/2000/svg";

const DEFINICOES_ICONES = {
    chat: [
        { tag: "path", attrs: { d: "M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5Z" } }
    ],
    pasta: [
        { tag: "path", attrs: { d: "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7Z" } }
    ],
    historico: [
        { tag: "path", attrs: { d: "M3 12a9 9 0 1 0 3-6.7L3 8" } },
        { tag: "path", attrs: { d: "M3 3v5h5" } },
        { tag: "path", attrs: { d: "M12 7v5l3 2" } }
    ],
    documento: [
        { tag: "path", attrs: { d: "M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Z" } },
        { tag: "path", attrs: { d: "M14 2v6h6" } },
        { tag: "path", attrs: { d: "M8 13h8" } },
        { tag: "path", attrs: { d: "M8 17h5" } }
    ],
    configuracoes: [
        { tag: "circle", attrs: { cx: "12", cy: "12", r: "3" } },
        { tag: "path", attrs: { d: "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33h.01a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82v.01a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1Z" } }
    ],
    banco: [
        { tag: "ellipse", attrs: { cx: "12", cy: "5", rx: "8", ry: "3" } },
        { tag: "path", attrs: { d: "M4 5v6c0 1.66 3.58 3 8 3s8-1.34 8-3V5" } },
        { tag: "path", attrs: { d: "M4 11v6c0 1.66 3.58 3 8 3s8-1.34 8-3v-6" } }
    ],
    setaBaixo: [
        { tag: "path", attrs: { d: "m6 9 6 6 6-6" } }
    ],
    enviar: [
        { tag: "path", attrs: { d: "M22 2 11 13" } },
        { tag: "path", attrs: { d: "M22 2 15 22 11 13 2 9 22 2Z" } }
    ],
    teclado: [
        { tag: "rect", attrs: { x: "2", y: "5", width: "20", height: "14", rx: "2" } },
        { tag: "path", attrs: { d: "M6 9h.01M10 9h.01M14 9h.01M18 9h.01M8 13h8" } }
    ],
    diagrama: [
        { tag: "rect", attrs: { x: "9", y: "3", width: "6", height: "4", rx: "1" } },
        { tag: "rect", attrs: { x: "3", y: "17", width: "6", height: "4", rx: "1" } },
        { tag: "rect", attrs: { x: "15", y: "17", width: "6", height: "4", rx: "1" } },
        { tag: "path", attrs: { d: "M12 7v5M6 17v-3a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v3" } }
    ],
    varinha: [
        { tag: "path", attrs: { d: "m15 4 5 5L8 21H3v-5L15 4Z" } },
        { tag: "path", attrs: { d: "m12 7 5 5" } }
    ],
    upload: [
        { tag: "path", attrs: { d: "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" } },
        { tag: "path", attrs: { d: "m17 8-5-5-5 5" } },
        { tag: "path", attrs: { d: "M12 3v12" } }
    ],
    lixeira: [
        { tag: "path", attrs: { d: "M3 6h18" } },
        { tag: "path", attrs: { d: "M8 6V4a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1v2" } },
        { tag: "path", attrs: { d: "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" } }
    ],
    atualizar: [
        { tag: "path", attrs: { d: "M21 12a9 9 0 0 0-9-9 9.75 9.75 0 0 0-6.74 2.74L3 8" } },
        { tag: "path", attrs: { d: "M3 3v5h5" } },
        { tag: "path", attrs: { d: "M3 12a9 9 0 0 0 9 9 9.75 9.75 0 0 0 6.74-2.74L21 16" } },
        { tag: "path", attrs: { d: "M16 16h5v5" } }
    ]
};

export function criarIcone(nome, documento = document) {
    const svg = documento.createElementNS(SVG_NS, "svg");
    svg.setAttribute("viewBox", "0 0 24 24");
    svg.setAttribute("fill", "none");
    svg.setAttribute("stroke", "currentColor");
    svg.setAttribute("stroke-width", "1.8");
    svg.setAttribute("stroke-linecap", "round");
    svg.setAttribute("stroke-linejoin", "round");
    svg.setAttribute("aria-hidden", "true");

    const formas = DEFINICOES_ICONES[nome] || [];
    for (const forma of formas) {
        const elemento = documento.createElementNS(SVG_NS, forma.tag);
        for (const [chave, valor] of Object.entries(forma.attrs)) {
            elemento.setAttribute(chave, valor);
        }
        svg.appendChild(elemento);
    }

    return svg;
}
