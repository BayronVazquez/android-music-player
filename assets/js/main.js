document.addEventListener('DOMContentLoaded', function () {
    // ---------------------------------------------------------------
    // Configuración: pon aquí el enlace de tu app cuando esté publicada
    // ---------------------------------------------------------------
    const PLAY_STORE_URL = "#"; // ej. "https://play.google.com/store/apps/details?id=www.soft_tech_mx.music_player"

    document.querySelectorAll("#playLink, #playLink2").forEach((a) => {
        a.href = PLAY_STORE_URL;
    });

    document.getElementById("year").textContent = new Date().getFullYear();

    // ---------------------------------------------------------------
    // Demo del reproductor (canciones de ejemplo, no se reproduce audio)
    // ---------------------------------------------------------------
    const songs = [
        { title: "Amanecer en la costa", artist: "Los Faroles", seconds: 214, colors: ["#ff7a59", "#7a2e1d"] },
        { title: "Carretera sin fin", artist: "Marea Alta", seconds: 187, colors: ["#5cd6c0", "#12453d"] },
        { title: "Noches de verano", artist: "Duo Cobre", seconds: 242, colors: ["#ffa58c", "#4a2318"] },
        { title: "Brisa", artist: "Pez Luna", seconds: 165, colors: ["#8e9bff", "#262a5c"] },
        { title: "Domingo lento", artist: "Casa Vieja", seconds: 203, colors: ["#ffd37a", "#5c4310"] },
    ];

    const list = document.getElementById("songList");
    const nowTitle = document.getElementById("nowTitle");
    const barFill = document.getElementById("barFill");
    const tCurrent = document.getElementById("tCurrent");
    const tTotal = document.getElementById("tTotal");
    const icoPlay = document.getElementById("icoPlay");
    const icoPause = document.getElementById("icoPause");

    let index = -1;
    let elapsed = 0;
    let timer = null;

    const fmt = (s) => `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, "0")}`;

    // Construir la lista
    songs.forEach((song, i) => {
        const li = document.createElement("li");
        li.innerHTML = `
    <span class="cover" style="background: linear-gradient(135deg, ${song.colors[0]}, ${song.colors[1]})"></span>
    <span class="s-info">
      <span class="s-title">${song.title}</span>
      <span class="s-artist">${song.artist}</span>
    </span>
    <span class="s-time">${fmt(song.seconds)}</span>`;
        li.addEventListener("click", () => select(i, true));
        list.appendChild(li);
    });

    function render() {
        [...list.children].forEach((li, i) => li.classList.toggle("active", i === index));
        const playing = timer !== null;
        icoPlay.hidden = playing;
        icoPause.hidden = !playing;

        if (index < 0) return;
        const song = songs[index];
        nowTitle.textContent = song.title;
        tTotal.textContent = fmt(song.seconds);
        tCurrent.textContent = fmt(elapsed);
        barFill.style.width = `${(elapsed / song.seconds) * 100}%`;
    }

    function stop() {
        clearInterval(timer);
        timer = null;
    }

    function play() {
        if (index < 0) index = 0;
        stop();
        timer = setInterval(() => {
            elapsed += 0.25;
            if (elapsed >= songs[index].seconds) return next();
            render();
        }, 250);
        render();
    }

    function select(i, autoplay) {
        index = (i + songs.length) % songs.length;
        elapsed = 0;
        stop();
        autoplay ? play() : render();
    }

    function next() { select(index + 1, true); }
    function prev() { select(elapsed > 3 ? index : index - 1, true); }

    document.getElementById("btnPlay").addEventListener("click", () => {
        timer ? (stop(), render()) : play();
    });
    document.getElementById("btnNext").addEventListener("click", () => (index < 0 ? select(0, true) : next()));
    document.getElementById("btnPrev").addEventListener("click", () => (index < 0 ? select(0, true) : prev()));

    render();

});