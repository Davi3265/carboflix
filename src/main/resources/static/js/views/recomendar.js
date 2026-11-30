// Recomendação de filmes por formulário (POST /recomendacoes).
import { api } from '../api.js';
import { sessao } from '../session.js';
import { $, $$, comCarregamento, esc, icone, formatarMedia, metaFilme, mostrarErro, limparErros, plural, poster, valorOuNulo } from '../ui.js';

const DURACOES = [['90', 'Até 90 min'], ['120', 'Até 120 min'], ['', 'Sem limite']];
const COMPANHIAS = [['SOZINHO', 'Sozinho'], ['CASAL', 'Casal'], ['FAMILIA', 'Família com crianças'], ['AMIGOS', 'Amigos']];
const CLIMAS = [['LEVE', 'Leve'], ['EMOCIONANTE', 'Emocionante'], ['TENSO', 'Tenso'], ['REFLEXIVO', 'Reflexivo']];
const LIMITE_DESCRICAO = 300;

export async function render(raiz, ctx) {
  const perfil = sessao.perfil;
  if (!perfil) {
    raiz.innerHTML = `
      <div class="page">
        <div class="empty">
          <strong>Escolha um perfil primeiro.</strong>
          A recomendação usa o tipo do perfil (adulto ou infantil) para filtrar a classificação indicativa.
          <div class="row" style="justify-content:center;margin-top:18px"><a class="btn btn-primary" href="#/perfis">Escolher perfil</a></div>
        </div>
      </div>`;
    return;
  }

  const categorias = (await api.categorias()).sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR'));
  if (!ctx.ehAtual()) return;

  const escolha = { categoriaIds: new Set(), duracao: '', companhia: 'SOZINHO', clima: 'LEVE' };
  const infantil = perfil.tipo === 'INFANTIL';

  const opcoes = (grupo, lista, atual) => lista.map(([valor, rotulo]) =>
    `<button type="button" class="chip ${valor === atual ? 'active' : ''}" data-grupo="${grupo}" data-valor="${valor}" aria-pressed="${valor === atual}">${esc(rotulo)}</button>`).join('');

  raiz.innerHTML = `
    <div class="page">
      <div class="page-head">
        <div>
          <h1 class="h1">Recomendar filme</h1>
          <p>Responda algumas perguntas e sugerimos 3 filmes do catálogo para ${esc(perfil.nomePerfil)}.</p>
        </div>
      </div>
      <div class="rec-layout">
        <form class="surface pad stack sticky" novalidate data-form>
          <div class="field" data-campo="categoriaIds">
            <span class="field-label">Quais gêneros você quer ver?</span>
            <div class="chips">
              ${categorias.length
                ? categorias.map((c) => `<button type="button" class="chip" data-cat="${c.id}" aria-pressed="false">${esc(c.nome)}</button>`).join('')
                : '<span class="hint">Nenhuma categoria cadastrada ainda.</span>'}
            </div>
            <span class="hint">Opcional. Pode escolher mais de um.</span>
          </div>
          <div class="field" data-campo="duracaoMaxMin">
            <span class="field-label">Quanto tempo você tem?</span>
            <div class="chips">${opcoes('duracao', DURACOES, escolha.duracao)}</div>
            <span class="field-error">${icone.alerta}<span></span></span>
          </div>
          <div class="field" data-campo="companhia">
            <span class="field-label">Com quem vai assistir?</span>
            <div class="chips">${opcoes('companhia', COMPANHIAS, escolha.companhia)}</div>
            ${infantil ? '<span class="hint">Perfil infantil: só entram filmes Livre e 10 anos.</span>' : '<span class="hint" data-dica-familia hidden>Com crianças, só entram filmes Livre, 10 e 12 anos.</span>'}
            <span class="field-error">${icone.alerta}<span></span></span>
          </div>
          <div class="field" data-campo="clima">
            <span class="field-label">Qual o clima?</span>
            <div class="chips">${opcoes('clima', CLIMAS, escolha.clima)}</div>
            <span class="field-error">${icone.alerta}<span></span></span>
          </div>
          <div class="field" data-campo="descricao">
            <label for="rec-descricao">Descreva o que você procura</label>
            <textarea class="input" id="rec-descricao" name="descricao" maxlength="${LIMITE_DESCRICAO}" placeholder="Ex.: algo divertido com aventura, sem cenas pesadas"></textarea>
            <span class="hint" data-contador>0/${LIMITE_DESCRICAO} · opcional</span>
            <span class="field-error">${icone.alerta}<span></span></span>
          </div>
          <div class="alert" hidden data-erro></div>
          <button type="submit" class="btn btn-primary btn-block" data-enviar>Recomendar filmes</button>
        </form>
        <section class="stack" data-resultado>
          <div class="empty"><strong>Suas recomendações aparecem aqui.</strong>Preencha o formulário e clique em "Recomendar filmes".</div>
        </section>
      </div>
    </div>`;

  const form = $('[data-form]', raiz);
  const resultado = $('[data-resultado]', raiz);

  $$('[data-cat]', form).forEach((b) => b.addEventListener('click', () => {
    const id = Number(b.dataset.cat);
    if (escolha.categoriaIds.has(id)) escolha.categoriaIds.delete(id); else escolha.categoriaIds.add(id);
    b.classList.toggle('active', escolha.categoriaIds.has(id));
    b.setAttribute('aria-pressed', escolha.categoriaIds.has(id));
  }));

  $$('[data-grupo]', form).forEach((b) => b.addEventListener('click', () => {
    const grupo = b.dataset.grupo;
    escolha[grupo] = b.dataset.valor;
    $$(`[data-grupo="${grupo}"]`, form).forEach((x) => {
      x.classList.toggle('active', x === b);
      x.setAttribute('aria-pressed', x === b);
    });
    const dica = $('[data-dica-familia]', form);
    if (dica) dica.hidden = escolha.companhia !== 'FAMILIA';
  }));

  const descricao = $('#rec-descricao', form);
  descricao.addEventListener('input', () => {
    $('[data-contador]', form).textContent = `${descricao.value.length}/${LIMITE_DESCRICAO} · opcional`;
  });

  form.addEventListener('submit', (e) => {
    e.preventDefault();
    limparErros(form);
    const botao = $('[data-enviar]', form);
    comCarregamento(botao, async () => {
      resultado.innerHTML = `
        <div class="loading rec-loading">
          <div class="spinner" role="status" aria-label="Carregando"></div>
          <span>Escolhendo os melhores filmes para você…</span>
        </div>`;
      try {
        const resposta = await api.recomendar({
          perfilId: perfil.id,
          categoriaIds: [...escolha.categoriaIds],
          duracaoMaxMin: escolha.duracao ? Number(escolha.duracao) : null,
          companhia: escolha.companhia,
          clima: escolha.clima,
          descricao: valorOuNulo(descricao.value),
        });
        if (!ctx.ehAtual()) return;
        desenharResultado(resposta);
      } catch (erro) {
        if (erro?.status === 401) return;
        resultado.innerHTML = '<div class="empty"><strong>Não foi possível recomendar agora.</strong>Confira o formulário e tente novamente.</div>';
        // Perfil apagado ou de outra conta: volta para a escolha de perfil.
        if (erro?.status === 404 && /perfil/i.test(erro.message)) {
          sessao.esquecerPerfil();
          ctx.navegar('#/perfis');
          return;
        }
        mostrarErro(form, erro);
      }
    });
  });

  function desenharResultado(resposta) {
    const itens = resposta.recomendacoes || [];
    const daIa = resposta.origem === 'IA';
    resultado.innerHTML = `
      <div class="section-head">
        <div>
          <h2 class="h2">${itens.length ? 'Recomendados para você' : 'Nenhum filme encontrado'}</h2>
          <span class="muted">${plural(itens.length, 'filme', 'filmes')} · ${daIa ? 'escolhidos pela IA' : 'escolhidos pelas regras do catálogo'}</span>
        </div>
      </div>
      ${resposta.aviso ? `<div class="notice">${icone.alerta}<span>${esc(resposta.aviso)}</span></div>` : ''}
      ${itens.map(({ filme, justificativa }) => `
        <article class="rec-card surface">
          <a href="#/filmes/${filme.id}" class="rec-poster" aria-label="Ver ${esc(filme.titulo)}">${poster(filme)}</a>
          <div class="rec-body">
            <a href="#/filmes/${filme.id}" class="h3">${esc(filme.titulo)}</a>
            <span class="card-meta">${metaFilme(filme)}</span>
            ${filme.categorias.length ? `<div class="chips">${filme.categorias.map((c) => `<span class="chip">${esc(c.nome)}</span>`).join('')}</div>` : ''}
            <span class="rating">${icone.estrela}${filme.totalAvaliacoes ? `<strong>${formatarMedia(filme.mediaAvaliacoes)}</strong><span class="muted">(${plural(filme.totalAvaliacoes, 'avaliação', 'avaliações')})</span>` : '<span class="muted">Sem avaliações</span>'}</span>
            <div class="rec-why">
              <span class="field-label">Por que assistir</span>
              <p>${esc(justificativa)}</p>
            </div>
          </div>
        </article>`).join('')}`;
    resultado.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  document.title = 'Recomendar · CarboFlix';
}
