package com.english.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import com.english.app.R
import com.english.app.ui.lessonlist.LessonListActivity
import com.english.app.ui.library.LibraryActivity
import com.english.app.ui.shadowing.ShadowingLessonListActivity

class HomeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        findViewById<Button>(R.id.startButton).setOnClickListener {
            startActivity(Intent(this, LessonListActivity::class.java))
        }

        findViewById<Button>(R.id.shadowingButton).setOnClickListener {
            startActivity(Intent(this, ShadowingLessonListActivity::class.java))
        }

        findViewById<Button>(R.id.libraryButton).setOnClickListener {
            startActivity(Intent(this, LibraryActivity::class.java))
        }
    }
}
