package www.soft_tech_mx.music_player

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.google.android.material.button.MaterialButton

class MainActivity : AppCompatActivity() {

    private lateinit var player: ExoPlayer
    private lateinit var btnPlay: MaterialButton
    private val titles = mutableListOf<String>()

    private val askPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) loadSongs() else showTitle("Sin permiso para leer tu música")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        player = ExoPlayer.Builder(this).build()
        btnPlay = findViewById(R.id.btnPlay)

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

        findViewById<ListView>(R.id.listSongs).setOnItemClickListener { _, _, position, _ ->
            player.seekTo(position, 0L)
            player.prepare()
            player.play()
        }

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                btnPlay.setIconResource(
                    if (isPlaying) android.R.drawable.ic_media_pause
                    else android.R.drawable.ic_media_play
                )
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                titles.getOrNull(player.currentMediaItemIndex)?.let { showTitle(it) }
            }
        })

        val permission =
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
            else Manifest.permission.READ_EXTERNAL_STORAGE

        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            loadSongs()
        } else {
            askPermission.launch(permission)
        }
    }

    private fun loadSongs() {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val items = mutableListOf<MediaItem>()

        contentResolver.query(
            collection,
            arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE),
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            "${MediaStore.Audio.Media.TITLE} ASC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val uri = ContentUris.withAppendedId(collection, cursor.getLong(0))
                items.add(MediaItem.fromUri(uri))
                titles.add(cursor.getString(1) ?: "Sin título")
            }
        }

        player.setMediaItems(items)
        if (items.isEmpty()) showTitle("No se encontraron canciones")

        findViewById<ListView>(R.id.listSongs).adapter =
            object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, titles) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val view = super.getView(position, convertView, parent) as TextView
                    view.setTextColor(Color.WHITE)
                    return view
                }
            }
    }

    private fun showTitle(text: String) {
        findViewById<TextView>(R.id.txtTitle).text = text
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}