package com.example.myapp010asharedtasklist

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.myapp010asharedtasklist.databinding.ActivityMainBinding
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var db: FirebaseFirestore
    private lateinit var adapter: TaskAdapter

    private val collectionName = "tasks_2026"
    private val priorities = listOf("Nízká", "Normální", "Vysoká")
    private var previousTasks: List<Task> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = Firebase.firestore

        createNotificationChannel()
        requestNotificationPermission()

        val priorityAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, priorities)
        priorityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerPriority.adapter = priorityAdapter
        binding.spinnerPriority.setSelection(priorities.indexOf("Normální"))

        adapter = TaskAdapter(
            tasks = emptyList(),
            onChecked = { task -> toggleCompleted(task) },
            onDelete = { task -> deleteTask(task) }
        )

        binding.recyclerViewTasks.adapter = adapter
        binding.recyclerViewTasks.layoutManager = LinearLayoutManager(this)

        binding.buttonAdd.setOnClickListener {
            val title = binding.inputTask.text.toString().trim()
            val priority = binding.spinnerPriority.selectedItem.toString()
            if (title.isNotEmpty()) {
                addTask(title, priority)
                binding.inputTask.text.clear()
                binding.spinnerPriority.setSelection(priorities.indexOf("Normální"))
            }
        }

        listenForTasks()
    }

    private fun addTask(title: String, priority: String) {
        val task = Task(title = title, completed = false, priority = priority)
        db.collection(collectionName).add(task)
    }

    private fun toggleCompleted(task: Task) {
        db.collection(collectionName)
            .whereEqualTo("title", task.title)
            .get()
            .addOnSuccessListener { docs ->
                for (doc in docs) {
                    db.collection(collectionName)
                        .document(doc.id)
                        .update("completed", !task.completed)
                }
            }
    }

    private fun deleteTask(task: Task) {
        db.collection(collectionName)
            .whereEqualTo("title", task.title)
            .get()
            .addOnSuccessListener { docs ->
                for (doc in docs) {
                    db.collection(collectionName)
                        .document(doc.id)
                        .delete()
                }
            }
    }

    private fun listenForTasks() {
        db.collection(collectionName)
            .addSnapshotListener { snapshots, _ ->
                val taskList = snapshots?.toObjects(Task::class.java) ?: emptyList()
                detectChanges(previousTasks, taskList)
                previousTasks = taskList
                adapter.submitList(taskList)
            }
    }

    private fun detectChanges(oldList: List<Task>, newList: List<Task>) {
        newList.forEach { newTask ->
            val oldTask = oldList.find { it.title == newTask.title }
            if (oldTask != null && !oldTask.completed && newTask.completed) {
                showNotification(
                    "Úkol dokončen",
                    "Úkol „${newTask.title}“ byl označen jako hotový."
                )
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "tasks_channel",
                "Task Notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ActivityCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
    }

    private fun showNotification(title: String, message: String) {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ActivityCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }

        val builder = NotificationCompat.Builder(this, "tasks_channel")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        with(NotificationManagerCompat.from(this)) {
            notify(System.currentTimeMillis().toInt(), builder.build())
        }
    }
}