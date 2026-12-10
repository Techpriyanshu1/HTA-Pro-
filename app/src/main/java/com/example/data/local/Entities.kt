package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val sourceType: String,
    val configJson: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "builds")
data class BuildEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val format: String,
    val status: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val signingSummary: String,
    val durationMs: Long,
    val downloadUrl: String,
    val aabDownloadUrl: String,
    val localFilePath: String,
    val logs: String,
    val iconInitials: String,
    val iconBgHex: String,
    val createdAt: Long
)
