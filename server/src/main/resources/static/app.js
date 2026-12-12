"use strict";

const state = { csrf: "", user: null, settings: null, activePanel: "request" };
let sessionMonitor = null;
const $ = (selector) => document.querySelector(selector);
const $$ = (selector) => [...document.querySelectorAll(selector)];

async function api(path, options = {}) {
    const method = (options.method || "GET").toUpperCase();
    const headers = { "Accept": "application/json", ...(options.headers || {}) };
    if (options.body) headers["Content-Type"] = "application/json";
    if (method !== "GET" && state.csrf) headers["X-CSRF-Token"] = state.csrf;
    const response = await fetch(path, { ...options, method, headers, credentials: "same-origin" });
    const body = await response.json().catch(() => ({ success: false, message: "Unrecognized server response / 服务器返回了无法识别的内容" }));
    if (!response.ok || !body.success) {
        const error = new Error(body.message || "Request failed. Please try again. / 请求失败，请稍后重试");
        error.status = response.status;
        throw error;
    }
    return body.data;
}

function toast(message, isError = false) {
    const element = $("#toast");
    element.textContent = message;
    element.classList.toggle("error", isError);
    element.classList.add("show");
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => element.classList.remove("show"), 3600);
}

function showLogin(message = "") {
    clearInterval(sessionMonitor);
    sessionMonitor = null;
    $("#app-view").classList.add("hidden");
    $("#login-view").classList.remove("hidden");
    $("#login-error").textContent = message;
    state.user = null;
}

async function showApp(session) {
    state.user = session;
    $("#current-user").textContent = session.name;
    $("#user-avatar").textContent = [...session.name][0] || "S";
    $("#login-view").classList.add("hidden");
    $("#app-view").classList.remove("hidden");
    updateRequestState();
    await Promise.all([loadSettings(), loadSongs("pending"), loadSongs("played")]);
    startSessionMonitor();
}

function startSessionMonitor() {
    clearInterval(sessionMonitor);
    sessionMonitor = setInterval(async () => {
        const currentName = state.user?.name;
        if (!currentName) return;
        try {
            const session = await api("/api/auth/session");
            if (session.role !== "student" || session.name !== currentName) {
                state.csrf = "";
                showLogin("This account signed in on another device. You have been signed out. / 该账号已在其他设备登录，你已掉线");
            }
        } catch (error) {
            // 网络暂时不可用时保留当前页面，下次继续检查。
        }
    }, 10000);
}

function updateRequestState() {
    const submitted = Boolean(state.user?.hasSubmitted);
    const open = state.settings?.requestsOpen !== false;
    $("#song-form").classList.toggle("hidden", submitted);
    $("#submitted-state").classList.toggle("hidden", !submitted);
    const status = $("#request-status");
    status.textContent = open ? "Open / 开放中" : "Closed / 暂未开放";
    status.classList.toggle("closed", !open);
    $("#submit-song").disabled = !open || submitted;
    $("#song-name").disabled = !open || submitted;
    $("#artist").disabled = !open || submitted;
    $("#message").disabled = !open || submitted;
}

function applySiteIdentity(settings) {
    const siteName = settings.siteName?.trim() || "HBIC校园点歌网站";
    const siteDescription = settings.siteDescription?.trim() || "Share a song and a story with our campus. / 用旋律连接彼此，让心意被整个校园听见。";
    $$('[data-site-name]').forEach((element) => element.textContent = siteName);
    $$('[data-site-description]').forEach((element) => element.textContent = siteDescription);
    document.title = `${siteName} · HBIC Campus Song Request`;
    $(".brand").setAttribute("aria-label", `${siteName}首页 / HBIC Campus Song Request home`);
    $('meta[name="description"]').setAttribute("content", siteDescription.replace(/\s+/g, " "));
}

async function loadSettings() {
    const settings = await api("/api/settings/public");
    state.settings = settings;
    applySiteIdentity(settings);
    $("#announcement-text").textContent = settings.announcement;
    $("#rules-content").textContent = settings.rules;
    $("#pending-count").textContent = settings.pendingCount;
    $("#played-count").textContent = settings.playedCount;
    $("#tab-pending-count").textContent = settings.pendingCount;
    updateRequestState();
}

function formatTime(value) {
    if (!value) return "—";
    return new Intl.DateTimeFormat("en-GB", {
        month: "short", day: "2-digit", hour: "2-digit", minute: "2-digit", hour12: false
    }).format(new Date(value));
}

function svgIcon(pathData, className = "") {
    const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    svg.setAttribute("viewBox", "0 0 24 24");
    svg.setAttribute("aria-hidden", "true");
    if (className) svg.setAttribute("class", className);
    const path = document.createElementNS("http://www.w3.org/2000/svg", "path");
    path.setAttribute("d", pathData);
    svg.append(path);
    return svg;
}

function emptySongs(played) {
    const container = document.createElement("div");
    container.className = "empty-state";
    container.append(svgIcon(played ? "m5 12 4 4L19 6" : "M9 18V5l11-2v13M9 8l11-2M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0Zm11-2a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z", "empty-icon"));
    const title = document.createElement("strong");
    title.textContent = played ? "No broadcast history yet / 还没有播放历史" : "Up Next is empty / 待播清单暂时为空";
    const text = document.createElement("span");
    text.textContent = played ? "Played songs will appear here. / 歌曲播放后，会在这里留下记录。" : "Approved requests will appear here. / 审核通过的歌曲会出现在这里。";
    container.append(title, text);
    return container;
}

function songElement(song, played, index) {
    const article = document.createElement("article");
    article.className = `song-item${played ? " played" : ""}`;
    const rank = document.createElement("div");
    rank.className = "song-rank";
    if (played) rank.append(svgIcon("m5 12 4 4L19 6"));
    else rank.textContent = String(index + 1).padStart(2, "0");
    const main = document.createElement("div");
    main.className = "song-main";
    const titleRow = document.createElement("div");
    titleRow.className = "song-title-row";
    const title = document.createElement("h3");
    title.textContent = song.songName;
    const artist = document.createElement("span");
    artist.textContent = song.artist;
    titleRow.append(title, artist);
    const meta = document.createElement("p");
    meta.className = "song-meta";
    meta.textContent = `${song.requesterName} · ${played ? "Played" : "Approved"} ${formatTime(played ? song.playedAt : song.reviewedAt || song.createdAt)}`;
    main.append(titleRow, meta);
    if (song.message) {
        const message = document.createElement("p");
        message.className = "song-message";
        message.textContent = song.message;
        main.append(message);
    }
    article.append(rank, main);
    if (!played) {
        const vote = document.createElement("button");
        vote.type = "button";
        vote.className = `vote-button${song.votedByMe ? " voted" : ""}`;
        vote.title = song.votedByMe ? "Remove your vote / 再次点击取消投票" : "Vote for this song / 为这首歌投票";
        vote.setAttribute("aria-label", vote.title);
        vote.disabled = state.settings?.votesOpen === false;
        const heart = svgIcon("M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1.1-1.1a5.5 5.5 0 0 0-7.8 7.8L12 21l8.8-8.6a5.5 5.5 0 0 0 0-7.8Z", "heart");
        const count = document.createElement("span");
        count.textContent = song.votes;
        vote.append(heart, count);
        vote.addEventListener("click", async () => {
            vote.disabled = true;
            try {
                const result = await api(`/api/songs/${song.id}/vote`, { method: "POST" });
                song.votes = result.votes;
                song.votedByMe = result.voted;
                count.textContent = result.votes;
                vote.classList.toggle("voted", result.voted);
                vote.title = result.voted ? "Remove your vote / 再次点击取消投票" : "Vote for this song / 为这首歌投票";
                vote.setAttribute("aria-label", vote.title);
                toast(result.voted ? "Vote added / 已为这首歌投上一票" : "Vote removed / 已取消投票");
            } catch (error) {
                handleError(error);
            } finally {
                vote.disabled = state.settings?.votesOpen === false;
            }
        });
        article.append(vote);
    } else {
        const votes = document.createElement("span");
        votes.className = "song-meta";
        votes.textContent = `${song.votes} votes / 票`;
        article.append(votes);
    }
    return article;
}

async function loadSongs(kind) {
    const played = kind === "played";
    const list = played ? $("#played-list") : $("#pending-list");
    try {
        const songs = await api(`/api/songs?filter=${kind}`);
        list.replaceChildren();
        if (!songs.length) {
            list.append(emptySongs(played));
            return;
        }
        songs.forEach((song, index) => list.append(songElement(song, played, index)));
    } catch (error) {
        handleError(error);
    }
}

function switchPanel(panel) {
    state.activePanel = panel;
    $$(".tab").forEach((tab) => {
        const active = tab.dataset.panel === panel;
        tab.classList.toggle("active", active);
        tab.setAttribute("aria-selected", String(active));
    });
    $$(".tab-panel").forEach((element) => element.classList.toggle("hidden", element.id !== `panel-${panel}`));
    if (panel === "pending" || panel === "played") {
        loadSongs(panel);
        loadSettings().catch(handleError);
    }
}

function handleError(error) {
    if (error.status === 401) showLogin("Your session has expired. Please sign in again. / 登录状态已失效，请重新登录");
    toast(error.message || "Something went wrong. Please try again. / 操作失败，请稍后重试", true);
}

$("#login-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const button = event.currentTarget.querySelector("button[type=submit]");
    button.disabled = true;
    $("#login-error").textContent = "";
    try {
        const session = await api("/api/auth/student/login", {
            method: "POST",
            body: JSON.stringify({ name: $("#student-name").value.trim() })
        });
        state.csrf = session.csrfToken;
        await showApp(session);
    } catch (error) {
        $("#login-error").textContent = error.message;
    } finally {
        button.disabled = false;
    }
});

$("#logout-button").addEventListener("click", async () => {
    try {
        await api("/api/auth/logout", { method: "POST" });
        state.csrf = "";
        $("#login-form").reset();
        showLogin();
        $("#student-name").focus();
    } catch (error) {
        handleError(error);
    }
});

$("#song-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const form = event.currentTarget;
    const button = $("#submit-song");
    button.disabled = true;
    $("#song-error").textContent = "";
    try {
        const result = await api("/api/songs", {
            method: "POST",
            body: JSON.stringify({
                songName: $("#song-name").value.trim(),
                artist: $("#artist").value.trim(),
                message: $("#message").value.trim()
            })
        });
        state.user.hasSubmitted = true;
        form.reset();
        $("#message-length").textContent = "0";
        updateRequestState();
        await Promise.all([loadSettings(), loadSongs("pending")]);
        toast(result.message || "Request submitted. Awaiting admin approval. / 点歌已提交，等待管理员审核");
    } catch (error) {
        if (error.status === 409) {
            state.user.hasSubmitted = true;
            updateRequestState();
        }
        $("#song-error").textContent = error.message;
        if (error.status === 401) handleError(error);
    } finally {
        button.disabled = state.settings?.requestsOpen === false || state.user?.hasSubmitted;
    }
});

$("#message").addEventListener("input", (event) => $("#message-length").textContent = event.target.value.length);
$$(".tab").forEach((tab) => tab.addEventListener("click", () => switchPanel(tab.dataset.panel)));
$$(".refresh-button").forEach((button) => button.addEventListener("click", async () => {
    await Promise.all([loadSongs(state.activePanel), loadSettings()]);
    toast("Playlist refreshed / 列表已刷新");
}));
$("#view-my-queue").addEventListener("click", () => switchPanel("pending"));
$("#rules-button").addEventListener("click", () => $("#rules-dialog").showModal());
$("#close-rules").addEventListener("click", () => $("#rules-dialog").close());
$("#rules-dialog").addEventListener("click", (event) => {
    if (event.target === event.currentTarget) event.currentTarget.close();
});

(async function initialize() {
    try {
        const settings = await api("/api/settings/public");
        state.settings = settings;
        applySiteIdentity(settings);
        $("#rules-content").textContent = settings.rules;
        const session = await api("/api/auth/session");
        state.csrf = session.csrfToken;
        if (session.role === "student") await showApp(session);
        else showLogin();
    } catch (error) {
        showLogin("Unable to connect. Please refresh and try again. / 系统暂时无法连接，请稍后刷新重试");
        toast(error.message, true);
    }
})();
