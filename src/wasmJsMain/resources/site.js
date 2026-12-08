'use strict';

// --- NAVIGATION ---
{
    const button = document.getElementById('menu-btn');
    const menu = document.getElementById('menu');
    button.addEventListener('click', () => {
        button.setAttribute('aria-expanded', String(menu.classList.toggle('open')));
    });
    menu.addEventListener('click', () => {
        menu.classList.remove('open');
        button.setAttribute('aria-expanded', 'false');
    });

    const links = document.querySelectorAll('.bar a[href^="#"]');
    const current = new IntersectionObserver(entries => {
        entries.filter(entry => entry.isIntersecting).forEach(entry => {
            links.forEach(link => link.classList.toggle('current', link.getAttribute('href') === `#${entry.target.id}`));
        });
    }, { rootMargin: '-40% 0px -40% 0px' });
    document.querySelectorAll('section[id]').forEach(section => current.observe(section));
}

// --- SCROLLING TO A SECTION ---
// Scripted, because browsers turn CSS smooth scrolling into a jump under reduced motion.
{
    const MIN_MILLIS = 350;
    const MAX_MILLIS = 800;
    const ease = at => at < 0.5 ? 4 * at * at * at : 1 - (((-2 * at) + 2) ** 3 / 2);
    let frame = 0;
    let arrival = 0;

    const stop = () => {
        cancelAnimationFrame(frame);
        clearTimeout(arrival);
    };
    ['wheel', 'touchstart', 'keydown', 'mousedown'].forEach(type => window.addEventListener(type, stop, { passive: true }));

    // The destination is re-read every frame: the page above it may still be loading and growing.
    function glideTo(destination) {
        stop();
        const from = window.scrollY;
        const aim = () => Math.max(0, Math.min(destination(), document.documentElement.scrollHeight - window.innerHeight));
        const millis = Math.max(MIN_MILLIS, Math.min(MAX_MILLIS, Math.abs(aim() - from) * 0.3));
        const start = performance.now();
        const step = now => {
            const at = Math.min(1, (now - start) / millis);
            window.scrollTo({ top: from + ((aim() - from) * ease(at)), behavior: 'instant' });
            if (at < 1) frame = requestAnimationFrame(step);
        };
        frame = requestAnimationFrame(step);
        // Animation frames stop while the page is not being drawn, so make sure it arrives.
        arrival = setTimeout(() => {
            cancelAnimationFrame(frame);
            window.scrollTo({ top: aim(), behavior: 'instant' });
        }, millis + 200);
    }

    document.addEventListener('click', event => {
        const link = event.target.closest('a[href^="#"]');
        if (!link || event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey) return;
        const target = document.getElementById(link.getAttribute('href').slice(1));
        if (!target) return;
        event.preventDefault();
        const headroom = parseFloat(getComputedStyle(document.documentElement).scrollPaddingTop) || 0;
        glideTo(() => target.id === 'top' ? 0 : target.getBoundingClientRect().top + window.scrollY - headroom);
        if (location.hash !== `#${target.id}`) history.pushState(null, '', `#${target.id}`);
    });
}

// --- SPECIFIC VERSIONS ---
{
    const toggle = document.getElementById('pinned-toggle');
    const body = document.getElementById('pinned-body');
    toggle.addEventListener('click', () => {
        const open = toggle.getAttribute('aria-expanded') !== 'true';
        toggle.setAttribute('aria-expanded', String(open));
        toggle.parentElement.classList.toggle('open', open);
        body.inert = !open;
    });
}

// --- SCROLL REVEAL ---
{
    const reveal = new IntersectionObserver(entries => {
        entries.filter(entry => entry.isIntersecting).forEach(entry => {
            entry.target.classList.add('visible');
            reveal.unobserve(entry.target);
        });
    }, { threshold: 0.08 });
    document.querySelectorAll('.reveal').forEach(element => reveal.observe(element));
}

// --- CLICK GUI ---
// A plain HTML copy of the ClickGUI stands in until the Compose one loads, and where it never does.
{
    const COLUMNS = 104;
    const STARS = 80;

    // Mirrors Backdrop.kt number for number, so nothing shifts when Compose takes over.
    function drawSky(canvas) {
        const context = canvas.getContext('2d');
        const { width, height } = canvas;
        const block = width / COLUMNS;

        const sky = context.createLinearGradient(0, 0, 0, height);
        [[0, '#2B1B45'], [0.42, '#6B2F63'], [0.7, '#C24E6E'], [0.88, '#F28A6A'], [1, '#FFC58F']]
            .forEach(([stop, color]) => sky.addColorStop(stop, color));
        context.fillStyle = sky;
        context.fillRect(0, 0, width, height);

        let seed = 20260119;
        const next = () => {
            seed = (Math.imul(seed, 1103515245) + 12345) & 0x7fffffff;
            return Math.fround(seed / 2147483647);
        };
        for (let star = 0; star < STARS; star++) {
            const x = next() * width;
            const y = next() * next() * height * 0.62;
            const side = block * (0.12 + (next() * 0.14));
            context.fillStyle = `rgba(255, 255, 255, ${0.18 + (next() * 0.5)})`;
            context.fillRect(x, y, side, side);
        }

        const moon = block * 5;
        const moonX = width * 0.79;
        const moonY = height * 0.42;
        context.fillStyle = 'rgba(255, 233, 220, 0.08)';
        context.fillRect(moonX - block, moonY - block, moon + (block * 2), moon + (block * 2));
        context.fillStyle = '#FFE9DC';
        context.fillRect(moonX, moonY, moon, moon);

        const ridge = (base, swell, phase, color) => {
            const floor = Math.floor(height * base / block);
            context.fillStyle = color;
            for (let column = 0; column <= COLUMNS; column++) {
                const wave = Math.sin((column * 0.09) + phase) + (0.6 * Math.sin((column * 0.23) + (phase * 2)));
                const top = (floor - Math.floor((wave * swell * 0.5) + (swell * 0.5))) * block;
                context.fillRect(column * block, top, block + 0.5, height - top);
            }
        };
        ridge(0.72, 5.5, 1.3, '#6E3460');
        ridge(0.83, 4, 4.1, '#44203F');
        ridge(0.93, 1.6, 2.2, '#2A1328');

        const dim = getComputedStyle(document.documentElement).getPropertyValue('--gui-dim-strength') || 0.6;
        context.fillStyle = `rgba(0, 0, 0, ${dim})`;
        context.fillRect(0, 0, width, height);
    }

    function buildWindows(container, categories) {
        const names = Object.keys(categories);
        container.style.setProperty('--columns', names.length);
        names.forEach((category, index) => {
            const win = document.createElement('div');
            win.className = 'gui-window';
            win.style.setProperty('--column', index);

            const head = document.createElement('div');
            head.className = 'gui-head';
            head.textContent = category;
            win.append(head);

            // A leading * marks a module that starts switched on.
            categories[category].forEach(entry => {
                const row = document.createElement('button');
                row.type = 'button';
                row.className = 'gui-row';
                row.tabIndex = -1;
                row.textContent = entry.replace(/^\*/, '');
                row.classList.toggle('on', entry.startsWith('*'));
                row.addEventListener('click', () => row.classList.toggle('on'));
                win.append(row);
            });
            container.append(win);
        });
    }

    const fallback = document.getElementById('clickgui-static');
    const live = document.getElementById('clickgui');
    const frame = fallback.parentElement;
    drawSky(fallback.querySelector('canvas'));
    buildWindows(document.getElementById('gui-windows'), window.LAMBDA_MODULES || {});

    // On narrow screens the frame scrolls sideways: start centred on the windows.
    frame.scrollLeft = (frame.scrollWidth - frame.clientWidth) / 2;

    live.addEventListener('contextmenu', event => event.preventDefault());

    const roomy = window.matchMedia('(min-width: 900px)');
    const frugal = navigator.connection && navigator.connection.saveData;
    let requested = false;

    function loadCompose() {
        if (requested || !roomy.matches || frugal || typeof WebAssembly !== 'object') return;
        requested = true;
        const script = document.createElement('script');
        script.src = 'clickgui.js';
        script.async = true;
        document.body.append(script);
    }

    // Main.kt sets data-ready once the Compose GUI has drawn.
    new MutationObserver(() => {
        if (live.dataset.ready) document.documentElement.classList.add('gui-live-ready');
    }).observe(live, { attributes: true, attributeFilter: ['data-ready'] });

    const idle = window.requestIdleCallback || (callback => setTimeout(callback, 200));
    if (document.readyState === 'complete') idle(loadCompose);
    else window.addEventListener('load', () => idle(loadCompose));
    roomy.addEventListener('change', loadCompose);
}

// --- DOWNLOADS ---
{
    const MAVEN_BASE = 'https://maven.lambda-client.org';
    const GROUP_PATH = 'com/lambda';
    const CLIENT = 'lambda';
    const LOADER = 'lambda-loader';
    const LOADER_GITHUB = 'https://github.com/lambda-client/lambda-loader';
    const CLIENT_PROPERTIES = 'https://raw.githubusercontent.com/lambda-client/lambda/HEAD/gradle.properties';
    const BARITONE_RELEASES = 'https://api.github.com/repos/cabaletta/baritone/releases?per_page=100';
    const BARITONE_PAGE = 'https://github.com/cabaletta/baritone/releases';
    const FETCH_TIMEOUT = 5000;
    const RELEASES_TIMEOUT = 15000;

    const setAll = (selector, text) => document.querySelectorAll(selector).forEach(element => element.textContent = text);

    function element(tag, className, text) {
        const made = document.createElement(tag);
        if (className) made.className = className;
        if (text !== undefined) made.textContent = text;
        return made;
    }

    // "0.1.0+1.21.11-dev.74" is client 0.1.0 for Minecraft 1.21.11, dev build 74.
    function parseVersion(version) {
        const [mod, rest = ''] = version.split('+');
        const [minecraft, build = ''] = rest.split('-');
        return { mod, minecraft: minecraft || null, build: build.replace('.', ' ') };
    }

    const jarUrl = (repo, artifact, version) =>
        `${MAVEN_BASE}/${repo}/${GROUP_PATH}/${artifact}/${encodeURIComponent(version)}/${artifact}-${version}.jar`;

    function fetchWithTimeout(url, timeoutMs = FETCH_TIMEOUT) {
        const controller = new AbortController();
        const timer = setTimeout(() => controller.abort(), timeoutMs);
        return fetch(url, { signal: controller.signal }).finally(() => clearTimeout(timer));
    }

    // Versions of an artifact in a maven repository ("stable" or "dev"), oldest first.
    // Empty when the repository has none yet, null when the maven could not be reached.
    async function fetchVersions(repo, artifact) {
        try {
            const response = await fetchWithTimeout(`${MAVEN_BASE}/${repo}/${GROUP_PATH}/${artifact}/maven-metadata.xml`);
            if (response.status === 404) return [];
            if (!response.ok) throw new Error(`HTTP ${response.status}`);
            const xml = new DOMParser().parseFromString(await response.text(), 'text/xml');
            return Array.from(xml.querySelectorAll('version')).map(version => version.textContent);
        } catch (error) {
            console.warn(`Could not list ${artifact} in ${repo}:`, error);
            return null;
        }
    }

    // --- CLIENT VERSIONS ---
    // data-dep name -> key in the client's gradle.properties
    const DEPENDENCIES = {
        fabricLoader: 'fabricLoaderVersion',
        fabricApi: 'fabricApiVersion',
        fabricKotlin: 'kotlinFabricVersion',
    };
    let minecraftShown = null;

    function applyClientProperties(properties) {
        document.querySelectorAll('[data-dep]').forEach(chip => {
            // Drop build metadata: "0.141.6+1.21.11" reads as 0.141.6.
            const version = properties[DEPENDENCIES[chip.dataset.dep]]?.split('+')[0];
            if (version) chip.textContent = `${version}+`;
        });
        if (properties.javaVersion) setAll('.dynamic-java-ver', properties.javaVersion);

        const minecraft = properties.minecraftVersion;
        if (!minecraft || minecraft === minecraftShown) return;
        minecraftShown = minecraft;
        setAll('.dynamic-mc-ver', minecraft);
        document.querySelectorAll('[data-modrinth]').forEach(link => {
            link.href = `https://modrinth.com/mod/${link.dataset.modrinth}/versions?g=${encodeURIComponent(minecraft)}&l=fabric`;
        });
        initBaritone(minecraft);
    }

    // The client's live gradle.properties replaces the copy baked in at build time (modules.js).
    async function loadClientProperties() {
        try {
            const response = await fetchWithTimeout(CLIENT_PROPERTIES);
            if (!response.ok) throw new Error(`HTTP ${response.status}`);
            applyClientProperties(Object.fromEntries(
                (await response.text()).split('\n')
                    .map(line => line.trim())
                    .filter(line => line && !line.startsWith('#') && line.includes('='))
                    .map(line => [line.slice(0, line.indexOf('=')).trim(), line.slice(line.indexOf('=') + 1).trim()])
            ));
        } catch (error) {
            console.warn('Could not read the client\'s gradle.properties from GitHub:', error);
        }
    }

    // --- LOADER ---
    async function initLoader() {
        const buttons = document.querySelectorAll('.dynamic-loader-dl');
        const label = document.getElementById('loader-ver');
        const latest = (await fetchVersions('stable', LOADER))?.at(-1);
        if (!latest) {
            buttons.forEach(button => button.href = LOADER_GITHUB);
            label.textContent = 'Latest release on GitHub';
            return;
        }
        const { mod, minecraft } = parseVersion(latest);
        buttons.forEach(button => button.href = jarUrl('stable', LOADER, latest));
        label.textContent = `Loader v${mod}${minecraft ? ` · MC ${minecraft}` : ''}`;
    }

    // --- BARITONE ---
    // Official releases are numbered independently of Minecraft; each one's notes open with
    // "For Minecraft 1.21.11." (or "1.21.9 and 1.21.10."), which is what gets matched.
    // The api jar is the variant that keeps baritone.api readable for other mods.
    const baritoneJar = release => release.assets.find(asset => /^baritone-api-fabric-.*\.jar$/.test(asset.name));

    async function findBaritone(minecraft) {
        // Cached for the visit: GitHub allows 60 unauthenticated API calls an hour.
        const key = `baritone-${minecraft}`;
        try {
            const kept = JSON.parse(sessionStorage.getItem(key));
            if (kept) return kept;
        } catch { /* no usable cache */ }

        const response = await fetchWithTimeout(BARITONE_RELEASES, RELEASES_TIMEOUT);
        if (!response.ok) throw new Error(`HTTP ${response.status}`);
        const release = (await response.json())
            .filter(candidate => !candidate.draft && !candidate.prerelease && baritoneJar(candidate))
            .filter(candidate => {
                const built = /^\s*For Minecraft ([^\n]*?)\.(\s|$)/.exec(candidate.body || '')?.[1] ?? '';
                return built.split(/,|\band\b/).map(version => version.trim()).includes(minecraft);
            })
            .sort((a, b) => b.tag_name.localeCompare(a.tag_name, undefined, { numeric: true }))[0];
        if (!release) throw new Error(`no release for Minecraft ${minecraft}`);

        const found = { version: release.tag_name.replace(/^v/, ''), url: baritoneJar(release).browser_download_url };
        try { sessionStorage.setItem(key, JSON.stringify(found)); } catch { /* fine without */ }
        return found;
    }

    async function initBaritone(minecraft) {
        const card = document.getElementById('baritone-dl');
        const label = document.getElementById('baritone-dl-label');
        const chip = card.querySelector('.dep-ver');
        let found = null;
        try {
            found = await findBaritone(minecraft);
        } catch (error) {
            console.warn('Could not find the Baritone release:', error);
        }
        // A newer Minecraft version may have been applied while this one was being looked up.
        if (minecraft !== minecraftShown) return;
        card.href = found?.url ?? BARITONE_PAGE;
        chip.textContent = found?.version ?? minecraft;
        label.textContent = found
            ? `Download Baritone ${found.version} for ${minecraft}`
            : `Find the release for ${minecraft} on GitHub`;
    }

    // --- VERSION LISTS ---
    function note(container, text, repo) {
        const box = element('div', 'version-note', text);
        if (repo) {
            const link = element('a', 'btn btn-small', 'Browse the maven');
            link.href = `${MAVEN_BASE}/#/${repo}/${GROUP_PATH}/${CLIENT}`;
            box.append(link);
        }
        container.replaceChildren(box);
    }

    function versionCard(repo, version, isLatest) {
        const { mod, minecraft, build } = parseVersion(version);
        const card = element('div', 'version');
        const about = element('div');
        const name = element('div', 'version-name', `v${mod}${build ? ` ${build}` : ''}`);
        if (isLatest) name.append(element('span', 'flag', 'Latest'));
        about.append(name, element('div', 'version-mc', minecraft ? `MC ${minecraft}` : version));

        const link = element('a', 'btn btn-small', 'Download JAR');
        link.href = jarUrl(repo, CLIENT, version);
        card.append(about, link);
        return card;
    }

    async function loadVersions(repo, containerId, nothingYet) {
        const container = document.getElementById(containerId);
        const versions = await fetchVersions(repo, CLIENT);
        if (versions === null) note(container, 'Unable to reach the maven.', repo);
        else if (versions.length === 0) note(container, nothingYet);
        else container.replaceChildren(...versions.reverse().map((version, index) => versionCard(repo, version, index === 0)));
    }

    document.getElementById('footer-year').textContent = new Date().getFullYear();
    if (window.LAMBDA_CLIENT) applyClientProperties(window.LAMBDA_CLIENT);
    loadClientProperties();
    loadVersions('stable', 'stable-list', 'No stable release yet. The dev builds are where the client is today.');
    loadVersions('dev', 'dev-list', 'No dev builds found.');
    initLoader();
}
