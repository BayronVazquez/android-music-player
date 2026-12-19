package www.soft_tech_mx.music_player

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.google.android.material.button.MaterialButton
import com.google.android.material.slider.Slider

// ---------------------------------------------------------------
// Modelo de datos
// ---------------------------------------------------------------
data class Song(
    val uri: Uri,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val albumId: Long
)

// ---------------------------------------------------------------
// Adaptador de la lista (usa item_song.xml)
// ---------------------------------------------------------------
class SongAdapter(
    context: Context,
    songs: MutableList<Song>
) : ArrayAdapter<Song>(context, 0, songs) {

    var selectedPosition = -1
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    private class Holder(view: View) {
        val cover: ImageView = view.findViewById(R.id.imgCover)
        val title: TextView = view.findViewById(R.id.txtSongTitle)
        val artist: TextView = view.findViewById(R.id.txtArtist)
        val duration: TextView = view.findViewById(R.id.txtDuration)
    }

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: LayoutInflater.from(context)
            .inflate(R.layout.item_song, parent, false)
            .also { it.tag = Holder(it) }
        val h = view.tag as Holder
        val song = getItem(position) ?: return view

        h.title.text = song.title
        h.artist.text = song.artist
        h.duration.text = formatTime(song.durationMs)

        val selected = position == selectedPosition
        h.title.setTextColor(
            if (selected) ContextCompat.getColor(context, R.color.coral) else Color.WHITE
        )
        if (selected) view.setBackgroundResource(R.drawable.bg_song_selected)
        else view.background = null

        // Portada del álbum (con placeholder si no existe)
        val artUri = ContentUris.withAppendedId(
            Uri.parse("content://media/external/audio/albumart"), song.albumId
        )
        h.cover.setImageURI(null) // evita parpadeos al reciclar vistas
        h.cover.setImageURI(artUri)
        if (h.cover.drawable == null) {
            h.cover.setImageResource(R.drawable.ic_music_note)
        }

        return view
    }
}

// ---------------------------------------------------------------
// Utilidad compartida
// ---------------------------------------------------------------
fun formatTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

// ---------------------------------------------------------------
// Activity principal
// ---------------------------------------------------------------
class MainActivity : AppCompatActivity() {

    private lateinit var player: ExoPlayer
    private lateinit var btnPlay: MaterialButton
    private lateinit var slider: Slider
    private lateinit var txtCurrent: TextView
    private lateinit var txtTotal: TextView
    private lateinit var listSongs: ListView
    private lateinit var adapter: SongAdapter

    private val songs = mutableListOf<Song>()
    private val handler = Handler(Looper.getMainLooper())
    private var isDragging = false

    private val askPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) loadSongs() else showTitle("Sin permiso para leer tu música")
        }

    // Actualiza la barra de progreso cada 500 ms
    private val tick = object : Runnable {
        override fun run() {
            val duration = player.duration.coerceAtLeast(1L)
            val position = player.currentPosition.coerceIn(0L, duration)

            if (!isDragging) {
                slider.valueTo = duration.toFloat()
                slider.value = position.toFloat()
                txtCurrent.text = formatTime(position)
            }
            txtTotal.text = formatTime(if (player.duration > 0) player.duration else 0L)

            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        setupEdgeToEdge()

        player = ExoPlayer.Builder(this).build()
        btnPlay = findViewById(R.id.btnPlay)
        slider = findViewById(R.id.sliderProgress)
        txtCurrent = findViewById(R.id.txtCurrent)
        txtTotal = findViewById(R.id.txtTotal)
        listSongs = findViewById(R.id.listSongs)

        adapter = SongAdapter(this, songs)
        listSongs.adapter = adapter

        setupControls()
        setupSlider()
        setupPlayerListener()

        handler.post(tick)

        val permission =
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
            else Manifest.permission.READ_EXTERNAL_STORAGE

        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            loadSongs()
        } else {
            askPermission.launch(permission)
        }
    }

    // Extiende el degradado hasta los bordes y evita que las barras tapen la UI
    private fun setupEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val root = findViewById<View>(R.id.root)
        val basePadding = (16 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(
                basePadding,
                bars.top + basePadding,
                basePadding,
                bars.bottom + basePadding
            )
            insets
        }
    }

    private fun setupControls() {
        btnPlay.setOnClickListener {
            if (player.isPlaying) {
                player.pause()
            } else if (player.mediaItemCount > 0) {
                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0, 0L)
                player.prepare()
                player.play()
            }
        }
        findViewById<View>(R.id.btnPrevious).setOnClickListener { player.seekToPrevious() }
        findViewById<View>(R.id.btnNext).setOnClickListener { player.seekToNext() }

        listSongs.setOnItemClickListener { _, _, position, _ ->
            player.seekTo(position, 0L)
            player.prepare()
            player.play()
        }
    }

    private fun setupSlider() {
        slider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                isDragging = true
            }

            override fun onStopTrackingTouch(slider: Slider) {
                player.seekTo(slider.value.toLong())
                isDragging = false
            }
        })
        slider.addOnChangeListener { _, value, fromUser ->
            if (fromUser) txtCurrent.text = formatTime(value.toLong())
        }
    }

    private fun setupPlayerListener() {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                btnPlay.setIconResource(
                    if (isPlaying) R.drawable.ic_pause
                    else R.drawable.ic_play
                )
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val index = player.currentMediaItemIndex
                adapter.selectedPosition = index
                songs.getOrNull(index)?.let { showTitle(it.title) }
                listSongs.smoothScrollToPosition(index)
            }
        })
    }

    private fun loadSongs() {
        songs.clear() // evita duplicados si se llama más de una vez

        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val items = mutableListOf<MediaItem>()

        val selection: String
        val selectionArgs: Array<String>

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+: RELATIVE_PATH (ej. "Music/Rock/")
            selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND " +
                    "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?"
            selectionArgs = arrayOf("Music/%")
        } else {
            // Android 9 o menor: ruta completa del archivo
            @Suppress("DEPRECATION")
            selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND " +
                    "${MediaStore.Audio.Media.DATA} LIKE ?"
            selectionArgs = arrayOf("%/Music/%")
        }

        contentResolver.query(
            collection,
            arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.ALBUM_ID
            ),
            selection,
            selectionArgs,
            "${MediaStore.Audio.Media.TITLE} ASC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val uri = ContentUris.withAppendedId(collection, cursor.getLong(0))
                val artist = cursor.getString(2)
                    ?.takeUnless { it == MediaStore.UNKNOWN_STRING }
                    ?: "Artista desconocido"

                songs.add(
                    Song(
                        uri = uri,
                        title = cursor.getString(1) ?: "Sin título",
                        artist = artist,
                        durationMs = cursor.getLong(3),
                        albumId = cursor.getLong(4)
                    )
                )
                items.add(MediaItem.fromUri(uri))
            }
        }

        player.setMediaItems(items)
        adapter.notifyDataSetChanged()

        if (items.isEmpty()) showTitle("No se encontraron canciones")
    }

    private fun showTitle(text: String) {
        findViewById<TextView>(R.id.txtTitle).text = text
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        player.release()
        super.onDestroy()
    }
}