import { criarIcone } from "./icones.js";

export function criarControladorNavegacao(rotas) {
    const listaNavegacao = document.getElementById("lista-navegacao");
    const trilhaPagina = document.getElementById("trilha-pagina");
    const barraLateral = document.getElementById("barra-lateral");
    const fundoMenuMobile = document.getElementById("fundo-menu-mobile");
    const botaoAbrirMenu = document.getElementById("botao-abrir-menu");
    const botaoFecharMenu = document.getElementById("botao-fechar-menu");

    const linksPorCaminho = new Map();
    const badgesPorCaminho = new Map();

    function fecharMenuMobile() {
        barraLateral.classList.remove("aberta");
        fundoMenuMobile.hidden = true;
        botaoAbrirMenu.setAttribute("aria-expanded", "false");
    }

    function abrirMenuMobile() {
        barraLateral.classList.add("aberta");
        fundoMenuMobile.hidden = false;
        botaoAbrirMenu.setAttribute("aria-expanded", "true");
    }

    function construirMenu() {
        listaNavegacao.replaceChildren();
        linksPorCaminho.clear();
        badgesPorCaminho.clear();

        for (const rota of rotas) {
            const item = document.createElement("li");
            item.className = "item-navegacao";

            const link = document.createElement("a");
            link.href = `#${rota.caminho}`;
            link.addEventListener("click", fecharMenuMobile);

            const iconeSpan = document.createElement("span");
            iconeSpan.className = "nav-icone";
            iconeSpan.appendChild(criarIcone(rota.icone));

            const rotuloSpan = document.createElement("span");
            rotuloSpan.className = "nav-rotulo";
            rotuloSpan.textContent = rota.titulo;

            link.append(iconeSpan, rotuloSpan);

            if (rota.comBadge) {
                const badge = document.createElement("span");
                badge.className = "nav-badge";
                badge.hidden = true;
                link.appendChild(badge);
                badgesPorCaminho.set(rota.caminho, badge);
            }

            item.appendChild(link);
            listaNavegacao.appendChild(item);
            linksPorCaminho.set(rota.caminho, link);
        }
    }

    function atualizarRotaAtiva(rotaAtiva) {
        trilhaPagina.textContent = rotaAtiva.titulo;
        for (const [caminho, link] of linksPorCaminho.entries()) {
            if (caminho === rotaAtiva.caminho) {
                link.setAttribute("aria-current", "page");
            } else {
                link.removeAttribute("aria-current");
            }
        }
    }

    function atualizarBadge(caminho, valor) {
        const badge = badgesPorCaminho.get(caminho);
        if (!badge) {
            return;
        }
        if (valor === null || valor === undefined) {
            badge.hidden = true;
            return;
        }
        badge.textContent = String(valor);
        badge.hidden = false;
    }

    botaoAbrirMenu.addEventListener("click", abrirMenuMobile);
    botaoFecharMenu.addEventListener("click", fecharMenuMobile);
    fundoMenuMobile.addEventListener("click", fecharMenuMobile);
    document.addEventListener("keydown", (evento) => {
        if (evento.key === "Escape" && barraLateral.classList.contains("aberta")) {
            fecharMenuMobile();
        }
    });

    construirMenu();

    return {
        atualizarRotaAtiva,
        atualizarBadge,
        fecharMenuMobile
    };
}
