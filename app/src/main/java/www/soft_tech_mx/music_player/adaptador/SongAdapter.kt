// Pon aquí la misma línea "package ..." de tu MainActivity

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.text.format.DateUtils
import android.util.LruCache
import android.util.Size
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.TextView
import www.soft_tech_mx.music_player.R
import java.util.concurrent.Executors

data class Song(
    val uri: Uri,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val albumId: Long
)

class SongAdapter(context: Context, songs: List<Song>) :
    ArrayAdapter<Song>(context, R.layout.item_song, songs) {

    private val executor = Executors.newFixedThreadPool(2)
    private val cache = LruCache<Uri, Bitmap>(60)

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView
            ?: LayoutInflater.from(context).inflate(R.layout.item_song, parent, false)
        val song = getItem(position)!!

        view.findViewById<TextView>(R.id.txtSongTitle).text = song.title
        view.findViewById<TextView>(R.id.txtArtist).text = song.artist
        view.findViewById<TextView>(R.id.txtDuration).text =
            DateUtils.formatElapsedTime(song.durationMs / 1000)
        loadCover(view.findViewById(R.id.imgCover), song)
        return view
    }

    private fun loadCover(image: ImageView, song: Song) {
        image.tag = song.uri
        image.setImageResource(android.R.drawable.ic_media_play)

        if (Build.VERSION.SDK_INT < 29) {
            val art = ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"), song.albumId
            )
            image.setImageURI(art)
            if (image.drawable == null) image.setImageResource(android.R.drawable.ic_media_play)
            return
        }

        cache.get(song.uri)?.let {
            image.setImageBitmap(it)
            return
        }

        executor.execute {
            val bitmap = try {
                context.contentResolver.loadThumbnail(song.uri, Size(200, 200), null)
            } catch (e: Exception) {
                null // La canción no tiene carátula
            } ?: return@execute

            cache.put(song.uri, bitmap)
            // La fila pudo reciclarse mientras se cargaba la imagen
            image.post { if (image.tag == song.uri) image.setImageBitmap(bitmap) }
        }
    }
}