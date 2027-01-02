// Command search of the docs site: a field in the middle of a star map, whose words build one /bp command and lead to its reference row and guide.
// Parts: texts, the command model, the field with its list (combobox), the star map, start on each page.
(function () {
  const TEXT = {
    ko: {
      label: "명령 찾기: 이름이나 하고 싶은 일을 적으세요",
      next: "다음에 올 말",
      meaning: "뜻으로 찾은 명령",
      functions: "이렇게 놓거나 고르는 패턴과 마스크",
      siblings: "바꿀 수 있는 말",
      none: "맞는 명령이 없습니다",
      docs: "문서 전체에서 찾기",
      reference: "명령 참조에서 보기",
      guide: "가이드: ",
      grammar: { pattern: "패턴 가이드", mask: "마스크 가이드", expression: "수식 가이드" },
      examples: "예시",
      foot: "위아래 키로 고르고 Enter로 넣기, 빈 칸에서 Backspace로 한 단계 뒤로",
      clear: "지우기",
      now: "지금",
      change: (word) => `${word}, 바꾸기`,
      count: (n) => `${n}개`,
      suggestions: (n) => `${n}개 추천`,
      places: ["종류", "동작", "인자"],
      pieces: "이을 수 있는 별",
      start: "명령 이름이나 하고 싶은 일",
      nextPlace: "동작",
      nextArgument: (example) => `예: ${example}`,
      done: "명령이 완성됐습니다",
      more: (n) => `${n}개 더 보기`,
      stop: "움직임 멈추기",
      move: "움직이기",
    },
    en: {
      label: "Find a command: type its name or what you want to do",
      next: "What comes next",
      meaning: "Found by meaning",
      functions: "Patterns and masks that do this",
      siblings: "Change to",
      none: "No command matches",
      docs: "Search all docs",
      reference: "Open in the reference",
      guide: "Guide: ",
      grammar: { pattern: "Pattern guide", mask: "Mask guide", expression: "Expression guide" },
      examples: "Examples",
      foot: "Up and Down to choose, Enter to add, Backspace in an empty field to go back",
      clear: "Clear",
      now: "now",
      change: (word) => `${word}, change`,
      count: (n) => String(n),
      suggestions: (n) => `${n} suggestions`,
      places: ["Group", "Action", "Argument"],
      pieces: "Stars to join",
      start: "A command or what you want to do",
      nextPlace: "action",
      nextArgument: (example) => `e.g. ${example}`,
      done: "The command is complete",
      more: (n) => `Show ${n} more`,
      stop: "Stop moving",
      move: "Move",
    },
  };

  const still = matchMedia("(prefers-reduced-motion: reduce)");
  let fields = 0;

  function el(tag, className, text) {
    const e = document.createElement(tag);
    if (className) e.className = className;
    if (text !== undefined) e.textContent = text;
    if (tag === "button") e.type = "button";
    return e;
  }

  function link(text, href) {
    const a = el("a", "", text);
    a.href = href;
    return a;
  }

  /** Text with the searched word marked. */
  function marked(tag, className, text, query) {
    const e = el(tag, className);
    const at = query ? text.toLowerCase().indexOf(query.toLowerCase()) : -1;
    if (at < 0) {
      e.textContent = text;
    } else {
      e.append(text.slice(0, at), el("mark", "", text.slice(at, at + query.length)), text.slice(at + query.length));
    }
    return e;
  }

  /** Words of a command line; quotes keep their spaces. */
  const words = (text) => text.match(/(?:"[^"]*"?|'[^']*'?|[^\s"'])+/g) || [];

  // ---- The command model ----

  function createModel(data, root) {
    const url = (path) => new URL(path, root).href;
    const commands = data.commands.map(([path, forms, about, aboutOther, guide, used, examples, also]) => ({
      path,
      forms,
      about,
      aboutOther,
      used,
      examples, // argument -> [value, ...], or "pattern" / "mask" for one example of each kind
      words: path.split(" "),
      also, // what people may call it instead
      guide: guide && { href: url(guide[0]), title: guide[1] },
      reference: url(data.reference + "#bp-" + path.replace(/ /g, "-")),
    }));
    const byPath = new Map(commands.map((c) => [c.path, c]));
    const under = (c, parts) => parts.every((word, i) => c.words[i] === word);

    /** The words that may follow these parts, with how many commands each leads to. */
    function children(parts) {
      const counts = new Map();
      for (const c of commands) {
        if (c.words.length > parts.length && under(c, parts)) {
          const word = c.words[parts.length];
          counts.set(word, (counts.get(word) || 0) + 1);
        }
      }
      return [...counts].map(([word, count]) => {
        const path = [...parts, word].join(" ");
        const command = byPath.get(path);
        return { word, count, last: !!command && count === 1, about: command ? command.about : data.groups[path] || "" };
      });
    }

    /** How well a command answers one word: its name first, then the other words for it, then how much of its help text the word is, then its guide section. */
    function score(c, word) {
      const last = c.words[c.words.length - 1];
      if (last === word) return 9;
      if (last.startsWith(word)) return 7;
      if (c.also.some((name) => name.startsWith(word))) return 6;
      if (c.words.includes(word)) return 5;
      if (c.path.includes(word)) return 4;
      const about = c.about.toLowerCase();
      const main = about.split(/ \(|\. /)[0]; // brackets and later sentences are details
      if (main.includes(word)) return 3 + (3 * word.length) / main.length;
      if (c.guide?.title.toLowerCase().includes(word)) return 2.5;
      return about.includes(word) || c.aboutOther.toLowerCase().includes(word) ? 2 : 0;
    }

    /** Commands whose name, search words or help text (in either language) have every searched word, best first. */
    function search(query, parts) {
      const wanted = words(query.toLowerCase());
      const found = [];
      for (const c of commands) {
        if (!under(c, parts)) continue;
        const scores = wanted.map((word) => score(c, word));
        if (scores.length && scores.every(Boolean)) {
          found.push([scores.reduce((a, b) => a + b) - c.words.length * 0.3 + c.used * 0.8, c]);
        }
      }
      return found.sort((a, b) => b[0] - a[0]).map((f) => f[1]);
    }

    /**
     * Pattern and mask functions by their names and search words, not by their description: that of cycle() names
     * gradient() to send people on, and must not answer for it.
     */
    function searchFunctions(query) {
      const wanted = words(query.toLowerCase());
      return data.functions.filter((f) => wanted.every((w) => f.value.startsWith(w) || f.words.some((name) => name.startsWith(w) || (w.length > 2 && name.includes(w)))));
    }

    /** What an argument is written in, when a page of its own explains that; "" for a plain value. */
    function grammar(c, argument) {
      const values = c.examples[argument];
      return typeof values === "string" ? values : argument === "expression" ? argument : "";
    }

    /** The argument names the shortest form needs, without the options. */
    function needed(c) {
      const shortest = c.forms.slice().sort((a, b) => a.length - b.length)[0] || "";
      return words(shortest).filter((a) => a !== "<opts>").map((a) => a.replace(/[<>]/g, ""));
    }

    return {
      commands,
      children,
      search,
      searchFunctions,
      needed,
      under,
      command: (parts) => byPath.get(parts.join(" ")),
      /** The page that explains an argument's grammar (pattern, mask, expression) or the options. */
      grammarHref: (grammar) => data.arguments[grammar] && url(data.arguments[grammar]),
      /** Example values of an argument: [value, name of its kind or ""]. */
      examples(c, argument, lang) {
        const values = c.examples[argument];
        return typeof values === "string" ? data.kinds[values].map((k) => [k.value, k[lang]]) : values.map((v) => [v, ""]);
      },
      grammar,
    };
  }

  // ---- The field and its list ----

  // Without a mouse, a focused field brings up a keyboard that covers the lower half of the screen.
  const touch = matchMedia("(hover: none) and (pointer: coarse)");

  function createField(host, model, lang, onChange) {
    const t = TEXT[lang];
    const id = "bp-cs" + ++fields;
    host.className = "cs";
    host.innerHTML = `<label class="cs-label" for="${id}"></label>
      <div class="cs-box"><span class="cs-pre" aria-hidden="true">/bp</span><span class="cs-parts"></span>
      <span class="cs-wrap"><span class="cs-ghost" aria-hidden="true"></span><input class="cs-in" id="${id}" role="combobox"
      aria-expanded="false" aria-controls="${id}-list" aria-autocomplete="list" autocomplete="off" autocapitalize="off" autocorrect="off"
      spellcheck="false" enterkeyhint="go"></span><button type="button" class="cs-btn" hidden></button></div>
      <div class="cs-pop" hidden><div class="cs-card" hidden></div><div role="listbox" id="${id}-list"></div>
      <div class="cs-foot"></div></div><span class="cs-sr" role="status"></span>`;
    const $ = (selector) => host.querySelector(selector);
    const input = $(".cs-in");
    const chips = $(".cs-parts");
    const pop = $(".cs-pop");
    const card = $(".cs-card");
    const list = $("[role=listbox]");
    const clear = $(".cs-btn");
    const status = $(".cs-sr");
    $(".cs-label").textContent = t.label;
    $(".cs-foot").textContent = t.foot;
    list.setAttribute("aria-label", t.label);
    clear.textContent = t.clear;
    clear.onpointerdown = keepKeyboard;

    let parts = [];
    let items = [];
    let selected = -1;
    let changing = -1; // the part whose siblings are listed
    let kept = ""; // what stood in the field when that began: it does not filter them
    let open = false;

    /** Back to the field; by touch only when its keyboard is up already, so that a tap never brings it up. */
    function refocus() {
      if (!touch.matches || document.activeElement === input) input.focus();
    }

    /** A tap on a button beside the field leaves the keyboard up. */
    function keepKeyboard(e) {
      if (touch.matches && document.activeElement === input) e.preventDefault();
    }

    function setParts(next) {
      parts = next;
      chips.replaceChildren(
        ...parts.map((word, i) => {
          const chip = el("button", "cs-part p" + Math.min(i, 1), word);
          chip.setAttribute("aria-haspopup", "listbox");
          chip.setAttribute("aria-label", t.change(word));
          chip.onclick = () => {
            changing = changing === i ? -1 : i;
            kept = input.value.trim();
            open = true;
            refocus();
            if (changing >= 0 && document.activeElement === input) input.select(); // typing replaces it
            render();
          };
          chip.onpointerdown = keepKeyboard;
          chip.onkeydown = (e) => {
            if (e.key === "ArrowRight") (chip.nextElementSibling || input).focus();
            if (e.key === "ArrowLeft" && chip.previousElementSibling) chip.previousElementSibling.focus();
          };
          return chip;
        }),
      );
    }

    function addSection(title, entries) {
      if (!entries.length) return;
      const heading = el("div", "cs-sec", title);
      heading.setAttribute("role", "presentation");
      list.append(heading);
      for (const entry of entries) {
        const i = items.push(entry) - 1;
        const row = el("div", entry.whole ? "cs-opt whole" : "cs-opt");
        row.id = `${id}-${i}`;
        row.setAttribute("role", "option");
        row.setAttribute("aria-selected", "false");
        row.append(marked("code", "", entry.name, entry.query), marked("span", "d", entry.about, entry.query), el("span", "n", entry.note || ""));
        row.onpointerdown = (e) => e.preventDefault();
        row.onpointermove = () => select(i, true);
        row.onclick = () => pick(i);
        list.append(row);
      }
    }

    function listSiblings(typed) {
      const before = parts.slice(0, changing);
      const fitting = model.children(before).filter((k) => k.word.startsWith(typed));
      addSection(
        t.siblings,
        fitting.map((k) => ({
          name: k.word,
          about: k.about,
          note: k.word === parts[changing] ? t.now : "",
          go() {
            const swapped = [...before, k.word, ...parts.slice(changing + 1)];
            const exists = model.command(swapped) || model.children(swapped).length;
            setParts(exists ? swapped : [...before, k.word]);
            changing = -1;
            input.value = "";
          },
        })),
      );
    }

    /** What the command does, its arguments with links to their pages, and where to read more. */
    function showCard(command, typed) {
      const given = words(typed);
      const current = given.length - (typed && !/\s$/.test(typed) ? 1 : 0);
      const longest = command.forms.slice().sort((a, b) => b.length - a.length)[0] || "";
      const form = el("div", "cs-form");
      form.append(el("code", "", "/bp " + command.path));
      words(longest).forEach((argument, i) => {
        const name = argument.replace(/[<>]/g, "");
        const href = model.grammarHref(name === "opts" ? name : model.grammar(command, name));
        const token = href ? link(argument, href) : el("span", "plain", argument);
        if (href && i === current) token.className = "now";
        form.append(token);
      });
      card.replaceChildren(el("p", "cs-desc", command.about), form, goLinks(command));
      card.hidden = false;

      const name = model.needed(command)[current];
      if (!name) return;
      const partial = given[current] || "";
      addSection(
        t.examples,
        model
          .examples(command, name, lang)
          .filter(([value]) => value !== partial && value.startsWith(partial))
          .map(([value, kind]) => ({
            name: value,
            about: kind,
            query: partial,
            go: () => (input.value = [...given.slice(0, current), value].join(" ") + " "),
          })),
      );
    }

    function goLinks(command) {
      const go = el("div", "cs-go");
      go.append(link(t.reference, command.reference));
      if (command.guide) go.append(link(t.guide + command.guide.title, command.guide.href));
      for (const grammar of new Set(model.needed(command).map((a) => model.grammar(command, a)).filter(Boolean))) {
        go.append(link(t.grammar[grammar], model.grammarHref(grammar)));
      }
      go.addEventListener("click", () => {
        open = false;
        render();
      });
      return go;
    }

    function listNext(word) {
      const next = model.children(parts).filter((k) => k.word.startsWith(word.toLowerCase()));
      addSection(
        t.next,
        next.slice(0, word ? 6 : 30).map((k) => ({
          name: k.word,
          about: k.about,
          query: word,
          note: k.last ? "" : t.count(k.count),
          go() {
            setParts([...parts, k.word]);
            input.value = "";
          },
        })),
      );
      if (!word) return;
      const functions = parts.length ? [] : model.searchFunctions(word).slice(0, 4);
      addSection(
        t.functions,
        functions.map((f) => ({
          name: f.value,
          about: f[lang],
          whole: true,
          query: word,
          go() {
            setParts(f.kind === "pattern" ? ["edit", "set"] : ["selection", "count"]);
            input.value = f.value;
          },
        })),
      );
      const shown = new Set(next.map((k) => [...parts, k.word].join(" ")));
      const found = model.search(word, parts).filter((c) => !shown.has(c.path));
      addSection(
        t.meaning,
        found.slice(0, 7).map((c) => ({
          name: c.path,
          about: c.about,
          query: word,
          go() {
            setParts(c.words);
            input.value = "";
          },
        })),
      );
      if (!items.length) addSection(t.none, [{ name: word, about: t.docs, go: () => searchDocs(word) }]);
    }

    /** Hands the word to the theme's own search. */
    function searchDocs(word) {
      const search = document.querySelector(".md-search__input");
      const toggle = document.getElementById("__search");
      if (!search || !toggle) return;
      open = false;
      if (!toggle.checked) toggle.click();
      search.value = word;
      search.focus();
      search.dispatchEvent(new KeyboardEvent("keyup", { bubbles: true }));
    }

    function render() {
      const typed = input.value;
      const word = typed.trim();
      const command = model.command(parts);
      items = [];
      selected = -1;
      list.replaceChildren();
      card.hidden = true;
      if (open && changing >= 0) {
        listSiblings(word === kept ? "" : word);
      } else if (open) {
        const follows = model.children(parts).some((k) => k.word.startsWith(word.toLowerCase()));
        if (command && (!word || !follows)) showCard(command, typed);
        if (!(command && word && !follows)) listNext(word);
      }
      [...chips.children].forEach((chip, i) => chip.setAttribute("aria-expanded", String(i === changing)));
      clear.hidden = !parts.length && !typed;
      $(".cs-ghost").hidden = !!typed;
      const show = open && (items.length > 0 || !card.hidden);
      pop.hidden = !show;
      host.classList.toggle("open", show);
      input.setAttribute("aria-expanded", String(show));
      input.removeAttribute("aria-activedescendant");
      status.textContent = open ? [command?.about, items.length || !command ? t.suggestions(items.length) : ""].filter(Boolean).join(". ") : "";
      if (word && items.length && card.hidden) select(0);
      onChange();
    }

    function select(i, byPointer) {
      list.querySelector("[aria-selected=true]")?.setAttribute("aria-selected", "false");
      selected = i;
      const row = document.getElementById(`${id}-${i}`);
      row.setAttribute("aria-selected", "true");
      input.setAttribute("aria-activedescendant", row.id);
      if (!byPointer) row.scrollIntoView({ block: "nearest" });
    }

    function pick(i) {
      open = true;
      items[i].go();
      if (open) refocus();
      if (touch.matches && document.activeElement !== input) open = false; // the stars show what comes next
      render();
      pop.scrollTop = 0;
    }

    function close() {
      if (!open && changing < 0) return;
      open = false;
      changing = -1;
      render();
    }

    function put(next, value) {
      setParts(next);
      input.value = value || "";
      open = false;
      changing = -1;
      render();
    }

    /** A typed or pasted "/bp edit walls stone" turns its command words into parts. */
    function takeWords() {
      let rest = input.value.replace(/^\s*\/?bp\s+/i, "");
      const next = [...parts];
      for (let m; (m = rest.match(/^(\S+)\s+([\s\S]*)$/)) && model.children(next).some((k) => k.word === m[1]); rest = m[2]) {
        next.push(m[1]);
      }
      if (next.length > parts.length) setParts(next);
      if (rest !== input.value) input.value = rest;
    }

    input.addEventListener("input", () => {
      open = true;
      if (changing < 0) takeWords();
      render();
    });
    input.addEventListener("keydown", (e) => {
      if (e.isComposing) return;
      const count = items.length;
      if (e.key === "ArrowDown" || e.key === "ArrowUp") {
        e.preventDefault();
        if (!open) {
          open = true;
          render();
        } else if (count) {
          select(e.key === "ArrowDown" ? (selected + 1) % count : (Math.max(selected, 0) - 1 + count) % count);
        }
      } else if (e.key === "Enter") {
        e.preventDefault();
        if (selected >= 0) pick(selected);
        else if (!card.hidden) card.querySelector(".cs-go a").click();
      } else if (e.key === "Escape") {
        if (changing >= 0) {
          changing = -1;
          render();
        } else {
          close();
        }
      } else if (e.key === "Backspace" && !input.value && parts.length) {
        e.preventDefault();
        setParts(parts.slice(0, -1));
        changing = -1;
        open = true;
        render();
      } else if (e.key === "ArrowLeft" && input.selectionEnd === 0 && chips.lastChild) {
        e.preventDefault();
        chips.lastChild.focus();
      }
    });
    // The theme opens its own search or pages on single letters; none of that while typing here.
    host.addEventListener("keydown", (e) => e.stopPropagation());
    $(".cs-box").addEventListener("click", (e) => {
      if (e.target.matches(".cs-box, .cs-pre")) input.focus();
    });
    host.addEventListener("focusout", (e) => {
      if (e.relatedTarget && !host.contains(e.relatedTarget)) close();
    });
    document.addEventListener("pointerdown", function outside(e) {
      if (!host.isConnected) document.removeEventListener("pointerdown", outside);
      else if (!host.contains(e.target)) close();
    });

    return {
      host,
      input,
      clear,
      chips,
      pop,
      refocus,
      close,
      goLinks,
      put,
      render,
      hint: (text) => ($(".cs-ghost").textContent = text),
      say: (text) => (status.textContent = text),
      showAll() {
        input.focus();
        open = true;
        render();
      },
      get parts() {
        return parts;
      },
      get open() {
        return open;
      },
    };
  }

  // ---- The star map ----

  // Where stars stand around the field in the middle, in percent of the map: [x, y]. The first few are balanced by themselves.
  const PLACES = {
    wide: [
      [22, 13], [78, 12], [50, 92], [50, 12], [21, 90], [80, 92], [13, 50], [88, 49], [36, 2],
      [64, 0], [36, 77], [65, 76], [7, 26], [93, 25], [6, 75], [94, 73], [36, 27], [64, 26],
    ],
    medium: [
      [31, 2], [69, 0], [50, 84], [50, 17], [12, 82], [88, 84], [12, 15], [88, 14],
      [31, 98], [69, 97], [11, 33], [89, 32], [11, 64], [89, 65],
    ],
    narrow: [
      [27, 27], [73, 24], [27, 69], [74, 66], [22, 14], [77, 11], [22, 83], [77, 80], [29, 1], [72, 97], [28, 98],
    ],
    // For patterns and masks: long values with the name of their kind above, and the guide's link below the field
    kinds: [[17, 10], [50, 0], [83, 12], [18, 88], [50, 97], [83, 86], [8, 44], [93, 44]],
    kindsNarrow: [[22, 0], [76, 7], [29, 18], [30, 75], [34, 90], [74, 25], [82, 91], [84, 76]],
  };
  // Colours as "r, g, b" in the stylesheet, which has them for the light and the dark site.
  const COLOURS = ["--star-group", "--star-action", "--star-argument"];
  const HUB_COLOUR = "--star-hub";

  function createStarMap(host, model, lang) {
    const t = TEXT[lang];
    const map = el("div", "sky");
    const canvas = el("canvas");
    const stop = el("button", "sky-stop");
    const group = el("div", "sky-stars");
    const hub = el("div", "sky-hub");
    const fieldHost = el("div");
    const done = el("div", "sky-done");
    canvas.setAttribute("aria-hidden", "true");
    group.setAttribute("role", "group");
    group.setAttribute("aria-label", t.pieces);
    hub.append(fieldHost, done);
    map.append(canvas, hub, group, stop);
    host.replaceChildren(map);

    const pen = canvas.getContext("2d");
    const mostUsed = Math.max(...model.commands.map((c) => c.used));
    const stars = new Map(); // key -> the star's button, place and colour
    const leaving = new Set(); // stars of the step before, on their way out
    let field = null;
    let box = null; // the field's box: every line starts at its edge
    let moving = true;
    let typing = false; // on a touch screen, from the focus of the field until it is left
    const gone = new AbortController(); // ends the listeners outside the map once the page has changed
    let visible = false;
    let frame = 0;
    let last = 0;
    let clock = 0;
    let slid = 0; // how far the sky behind has moved, one step for every chosen word
    let size = { width: 0, height: 0 };
    let middle = { x: 0, y: 0, w: 0, h: 0 }; // centre and half size of the field

    /** With the keyboard up: the field right below the page's header and the list down to the keyboard. */
    function fitAboveKeyboard(align) {
      if (!host.isConnected) gone.abort();
      if (!typing || !host.isConnected || !window.visualViewport) return;
      const view = window.visualViewport;
      const header = document.querySelector(".md-header")?.getBoundingClientRect().bottom || 0;
      const top = Math.max(view.offsetTop, header) + 8;
      if (align) window.scrollBy({ top: box.getBoundingClientRect().top - top, behavior: "instant" });
      const room = view.offsetTop + view.height - box.getBoundingClientRect().bottom - 14;
      field.pop.style.maxHeight = Math.max(room, 96) + "px";
    }

    /** What may come next: the hint and the words, or the command once it is complete. */
    function nextWords() {
      const parts = field.parts;
      const command = model.command(parts);
      const children = model.children(parts);
      if (children.length && !(command && command.forms.length)) {
        const best = (path) => Math.max(...model.commands.filter((c) => model.under(c, path)).map((c) => c.used));
        const place = Math.min(parts.length, 1);
        const found = children
          .map((k) => ({ word: k.word, place, path: [...parts, k.word] }))
          .map((w) => [best(w.path), w])
          .sort((a, b) => b[0] - a[0])
          .map(([used, w]) => ({ ...w, share: Math.min(used / mostUsed, 1) })); // the more the guides use it, the larger
        return { hint: parts.length ? t.nextPlace : t.start, words: found };
      }
      if (!command) return { hint: "", words: [] };
      const given = words(field.input.value).length;
      const name = model.needed(command)[given];
      if (!name) return { hint: "", words: [], command };
      const grammar = model.grammar(command, name);
      const found = model.examples(command, name, lang).map(([word, kind]) => ({ word, kind, place: 2, argument: name, given }));
      return { hint: t.nextArgument(found[0].word), words: found, grammar };
    }

    function draw(moveFocus) {
      const next = nextWords();
      const narrow = size.width < 560;
      const kinds = next.words.some((w) => w.kind);
      const places = PLACES[kinds ? (narrow ? "kindsNarrow" : "kinds") : narrow ? "narrow" : size.width < 900 ? "medium" : "wide"];
      const shown = new Set();
      const fits = next.words.length <= places.length ? next.words.length : places.length - 1;
      field.hint(next.hint);
      done.hidden = !next.command && !next.grammar;
      if (next.command) {
        done.replaceChildren(el("p", "", next.command.about), field.goLinks(next.command));
      } else if (next.grammar) {
        const go = el("div", "cs-go");
        go.append(link(t.grammar[next.grammar], model.grammarHref(next.grammar)));
        done.replaceChildren(go);
      }
      measure();

      next.words.slice(0, fits).forEach((w, i) => {
        const key = w.argument ? `=${w.given} ${w.word}` : w.path.join(" ");
        shown.add(key);
        place(key, w, places[i], w.share ?? 0.8 - i * 0.08, () => take(w));
      });
      if (fits < next.words.length) {
        shown.add("...");
        place("...", { word: t.more(next.words.length - fits), faint: true }, places[fits], 0, field.showAll);
      }
      const taken = field.parts.join(" ");
      const lastGiven = words(field.input.value);
      const takenArgument = `=${lastGiven.length - 1} ${lastGiven[lastGiven.length - 1]}`;
      for (const [key, star] of stars) {
        if (!shown.has(key)) leave(key, star, key === taken || key === takenArgument);
      }
      stop.hidden = still.matches;
      if (moveFocus) (group.querySelector(".star:not(.gone)") || done.querySelector("a") || field.input).focus();
      if (!field.open && host.contains(document.activeElement)) field.say(next.command ? t.done : next.hint);
      wake();
    }

    function take(w) {
      const byKeyboard = document.activeElement.matches(".star:focus-visible");
      if (w.argument) field.put(field.parts, [...words(field.input.value), w.word].join(" ") + " ");
      else field.put(w.path);
      if (byKeyboard) draw(true);
    }

    // ---- Stars ----

    /** Puts a star on the map; a new one comes out of the field. */
    function place(key, w, at, share, onclick) {
      let s = stars.get(key);
      if (!s) {
        const button = el("button", "star" + (w.faint ? " faint" : ""));
        button.append(el("i"), el("small", "", w.kind), el("code"));
        group.append(button);
        s = { button, x: middle.x, y: middle.y, alpha: 0, phase: stars.size * 2.4, colour: w.faint ? HUB_COLOUR : COLOURS[w.place] };
        button.style.setProperty("--star", `var(${s.colour})`);
        stars.set(key, s);
      }
      s.button.children[2].textContent = w.word;
      if (!w.faint) s.button.setAttribute("aria-label", `${w.kind || w.argument || t.places[w.place]} ${w.word}`);
      s.button.onclick = onclick;
      s.scale = 0.6 + 0.95 * share; // share: 0 the smallest, 1 the largest
      s.button.style.setProperty("--size", s.scale);
      s.button.dataset.rays = share > 0.7 ? "eight" : share > 0.45 ? "six" : share > 0.2 ? "four" : "ring";
      s.half = s.button.offsetWidth / 2;
      const x = (at[0] / 100) * size.width;
      s.goalX = Math.min(Math.max(x, s.half + 8), size.width - s.half - 8);
      s.goalY = 34 + (at[1] / 100) * (size.height - 86);
      s.goalAlpha = 1;
    }

    /** A star that is no longer offered fades where it is; the picked one goes into the field. */
    function leave(key, s, picked) {
      stars.delete(key);
      leaving.add(s);
      s.button.classList.add("gone");
      s.button.tabIndex = -1;
      s.button.setAttribute("aria-hidden", "true");
      s.button.onclick = null;
      s.goalAlpha = 0;
      if (picked) {
        s.goalX = middle.x;
        s.goalY = middle.y;
      }
    }

    // ---- Drawing ----

    // The same far stars on every visit: x, y, size, brightness, depth.
    let seed = 11;
    const random = () => (seed = (seed * 48271) % 2147483647) / 2147483647;
    const far = Array.from({ length: 130 }, () => [random(), random(), 0.4 + random() ** 4 * 1.3, 0.15 + random() * 0.5, 0.3 + random() * 0.7]);

    function measure() {
      const a = map.getBoundingClientRect();
      const b = box.getBoundingClientRect();
      middle = { x: b.left - a.left + b.width / 2, y: b.top - a.top + b.height / 2, w: b.width / 2, h: b.height / 2 };
    }

    function paint(now) {
      frame = 0;
      const dt = Math.min((now - last) / 1000, 0.05);
      last = now;
      const quick = still.matches ? 1 : 1 - Math.exp(-dt * 6);
      const drifting = moving && !still.matches && !group.matches(":hover, :focus-within");
      clock += drifting ? dt : 0;
      let settled = true;
      const depth = field.parts.length + words(field.input.value).length;
      slid += (depth - slid) * quick;
      if (Math.abs(depth - slid) > 0.002) settled = false;
      for (const s of [...stars.values(), ...leaving]) {
        s.x += (s.goalX - s.x) * quick;
        s.y += (s.goalY - s.y) * quick;
        s.alpha += (s.goalAlpha - s.alpha) * (s.goalAlpha ? quick : Math.min(1, quick * 1.8));
        if (Math.abs(s.goalX - s.x) + Math.abs(s.goalY - s.y) > 0.2 || Math.abs(s.goalAlpha - s.alpha) > 0.01) settled = false;
        s.px = s.x + Math.sin(clock * 0.5 + s.phase) * 3.5;
        s.py = s.y + Math.cos(clock * 0.4 + s.phase * 1.7) * 3.5;
        s.button.style.transform = `translate(${s.px - s.half}px, ${s.py - 14}px)`;
        s.button.style.opacity = s.alpha;
        if (!s.goalAlpha && s.alpha < 0.02) {
          leaving.delete(s);
          s.button.remove();
        }
      }
      drawSky();
      if (visible && (drifting || !settled)) wake();
    }

    function drawSky() {
      const { width, height } = size;
      const style = getComputedStyle(map);
      const colour = (name) => style.getPropertyValue(name);
      const hubColour = colour(HUB_COLOUR);
      const farColour = colour("--star-far");
      const strength = Number(colour("--line"));
      pen.clearRect(0, 0, width, height);
      for (const [x, y, r, light, near] of far) {
        const twinkle = 0.75 + 0.25 * Math.sin(clock * 0.9 + x * 40);
        pen.fillStyle = `rgba(${farColour}, ${light * twinkle})`;
        pen.beginPath();
        pen.arc((((x * width - slid * 26 * near) % width) + width) % width, y * height, r, 0, 7);
        pen.fill();
      }
      if (Number(colour("--chart"))) drawChart(farColour);
      for (const s of [...stars.values(), ...leaving]) {
        const dx = s.px - middle.x;
        const dy = s.py - middle.y;
        const edge = Math.min(middle.w / Math.abs(dx || 1), middle.h / Math.abs(dy || 1)); // where the line leaves the field
        const end = 1 - (5 + 8 * s.scale) / Math.hypot(dx, dy); // just short of the star, as on a star chart
        if (edge >= end) continue;
        const aimed = s.button.matches(":hover, :focus-visible");
        const light = s.alpha * (aimed ? 0.95 : strength);
        const line = pen.createLinearGradient(middle.x + dx * edge, middle.y + dy * edge, s.px, s.py);
        line.addColorStop(0, `rgba(${hubColour}, ${light * 0.7})`);
        line.addColorStop(1, `rgba(${colour(s.colour)}, ${light})`);
        pen.strokeStyle = line;
        pen.lineWidth = aimed ? 1.8 : 1;
        pen.beginPath();
        pen.moveTo(middle.x + dx * edge, middle.y + dy * edge);
        pen.lineTo(middle.x + dx * end, middle.y + dy * end);
        pen.stroke();
      }
    }

    /** The printed chart of the light site: two circles of the sky and a dashed path across them. */
    function drawChart(ink) {
      const { width, height } = size;
      const oval = (part, tilt, light) => {
        pen.strokeStyle = `rgba(${ink}, ${light})`;
        pen.beginPath();
        pen.ellipse(width / 2, height / 2, width * part[0], height * part[1], tilt, 0, 7);
        pen.stroke();
      };
      pen.lineWidth = 1;
      oval([0.29, 0.31], 0, 0.16);
      oval([0.49, 0.52], 0, 0.16);
      pen.setLineDash([2, 5]);
      oval([0.47, 0.24], -0.13, 0.34);
      pen.setLineDash([]);
    }

    function wake() {
      if (!frame && visible) frame = requestAnimationFrame(paint);
    }

    function resize() {
      const width = map.clientWidth;
      const height = map.clientHeight;
      if (!width || (width === size.width && height === size.height)) return;
      size = { width, height };
      const scale = Math.min(devicePixelRatio || 1, 2);
      canvas.width = width * scale;
      canvas.height = height * scale;
      pen.setTransform(scale, 0, 0, scale, 0, 0);
      draw();
    }

    function setMoving(on) {
      moving = on;
      stop.textContent = on ? t.stop : t.move;
      wake();
    }

    stop.onclick = () => setMoving(!moving);
    for (const event of ["pointerout", "pointerover", "focusin", "focusout"]) group.addEventListener(event, wake);
    still.addEventListener("change", () => host.isConnected && draw());
    field = createField(fieldHost, model, lang, () => {
      if (!field) return;
      map.classList.toggle("typing", typing && field.open);
      if (size.width) draw();
      fitAboveKeyboard(false); // the field may have grown by a line
    });
    box = fieldHost.querySelector(".cs-box");
    field.clear.onclick = () => {
      field.put([]);
      field.refocus();
      if (typing) field.showAll();
    };
    field.input.addEventListener("focus", () => {
      if (!touch.matches || typing) return;
      typing = true;
      field.showAll();
      fitAboveKeyboard(true);
    });
    field.input.addEventListener("blur", () => {
      // later, so that a tap on a link of the list still meets it in its place
      setTimeout(() => {
        if (!typing || fieldHost.contains(document.activeElement)) return;
        typing = false;
        field.pop.style.maxHeight = "";
        field.close();
        field.render();
      }, 250);
    });
    visualViewport?.addEventListener("resize", () => fitAboveKeyboard(true), { signal: gone.signal });
    visualViewport?.addEventListener("scroll", () => fitAboveKeyboard(false), { signal: gone.signal });
    setMoving(true);
    new ResizeObserver(resize).observe(map);
    new MutationObserver(wake).observe(document.body, { attributeFilter: ["data-md-color-scheme"] });
    new IntersectionObserver((entries) => {
      visible = entries[entries.length - 1].isIntersecting;
      wake();
    }).observe(map);
    resize();
    // Widths are measured again once the site's fonts are there.
    document.fonts?.ready.then(() => {
      if (host.isConnected) draw();
    });
  }

  // ---- Start ----

  async function start() {
    const host = document.querySelector(".bp-commands[data-src]:empty");
    if (!host) return;
    const source = new URL(host.dataset.src, location.href);
    try {
      const answer = await fetch(source);
      if (!answer.ok) throw new Error(`${source.pathname}: ${answer.status}`);
      const model = createModel(await answer.json(), new URL("../", source));
      createStarMap(host, model, document.documentElement.lang === "en" ? "en" : "ko");
    } catch (error) {
      // The page is complete without the search: leave no empty gap.
      host.hidden = true;
      console.warn("Command search:", error);
    }
  }

  if (window.document$) window.document$.subscribe(start);
  else if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", start);
  else start();
})();
