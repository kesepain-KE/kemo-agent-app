package com.kesepain.kemoapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.theme.LocalKemoDarkTheme
import com.kesepain.kemoapp.ui.theme.LocalKemoIconPalette

internal enum class KemoGlyph(@DrawableRes val light: Int, @DrawableRes val dark: Int) {
    NewChat(R.drawable.ic_new_chat, R.drawable.ic_new_chat_dark),
    Sidebar(R.drawable.ic_sidebar_menu, R.drawable.ic_sidebar_menu_dark),
    History(R.drawable.ic_history_sessions, R.drawable.ic_history_sessions_dark),
    Search(R.drawable.ic_search_cmd, R.drawable.ic_search_cmd_dark),
    Model(R.drawable.ic_model_reasoning, R.drawable.ic_model_reasoning_dark),
    Guidance(R.drawable.ic_guidance, R.drawable.ic_guidance_dark),
    Compress(R.drawable.ic_compress_context, R.drawable.ic_compress_context_dark),
    UndoRound(R.drawable.ic_undo_round, R.drawable.ic_undo_round_dark),
    Workbench(R.drawable.ic_workbench, R.drawable.ic_workbench_dark),
    Cron(R.drawable.ic_cron_watch, R.drawable.ic_cron_watch_dark),
    Tokens(R.drawable.ic_token_usage, R.drawable.ic_token_usage_dark),
    TaskPlan(R.drawable.ic_task_plan, R.drawable.ic_task_plan_dark),
    Device(R.drawable.ic_device_command, R.drawable.ic_device_command_dark),
    Download(R.drawable.ic_artifacts_download, R.drawable.ic_artifacts_download_dark),
    Knowledge(R.drawable.ic_knowledge_ref, R.drawable.ic_knowledge_ref_dark),
    Skills(R.drawable.ic_skills_ref, R.drawable.ic_skills_ref_dark),
    Modules(R.drawable.ic_expands_read, R.drawable.ic_expands_read_dark),
    Configuration(R.drawable.ic_config_status, R.drawable.ic_config_status_dark),
    Attachment(R.drawable.ic_attach_upload, R.drawable.ic_attach_upload_dark),
    Send(R.drawable.ic_send_message, R.drawable.ic_send_message_dark),
    Stop(R.drawable.ic_stop_run, R.drawable.ic_stop_run_dark),
    Copy(R.drawable.ic_copy_msg, R.drawable.ic_copy_msg_dark),
    Theme(R.drawable.ic_theme_toggle, R.drawable.ic_theme_toggle_dark),
    Back(R.drawable.ic_nav_back, R.drawable.ic_nav_back_dark),
    Close(R.drawable.ic_nav_close, R.drawable.ic_nav_close_dark),
    More(R.drawable.ic_nav_more, R.drawable.ic_nav_more_dark),
    Expand(R.drawable.ic_expand, R.drawable.ic_expand_dark),
    Collapse(R.drawable.ic_collapse, R.drawable.ic_collapse_dark),
    Refresh(R.drawable.ic_refresh_reconnect, R.drawable.ic_refresh_reconnect_dark),
    Latest(R.drawable.ic_scroll_to_bottom, R.drawable.ic_scroll_to_bottom_dark),
    Favorite(R.drawable.ic_favorite_outline, R.drawable.ic_favorite_outline_dark),
    Favorited(R.drawable.ic_favorite_filled, R.drawable.ic_favorite_filled_dark),
    Pin(R.drawable.ic_pin, R.drawable.ic_pin_dark),
    Unpin(R.drawable.ic_unpin, R.drawable.ic_unpin_dark),
    Rename(R.drawable.ic_rename, R.drawable.ic_rename_dark),
    Delete(R.drawable.ic_delete_trash, R.drawable.ic_delete_trash_dark),
    Regenerate(R.drawable.ic_regenerate, R.drawable.ic_regenerate_dark),
    Folder(R.drawable.ic_folder, R.drawable.ic_folder_dark),
    File(R.drawable.ic_file_generic, R.drawable.ic_file_generic_dark),
    Camera(R.drawable.ic_camera, R.drawable.ic_camera_dark),
    Gallery(R.drawable.ic_gallery, R.drawable.ic_gallery_dark),
    Image(R.drawable.ic_media_image, R.drawable.ic_media_image_dark),
    Audio(R.drawable.ic_media_audio, R.drawable.ic_media_audio_dark),
    Video(R.drawable.ic_media_video, R.drawable.ic_media_video_dark),
    Play(R.drawable.ic_play, R.drawable.ic_play_dark),
    Pause(R.drawable.ic_pause, R.drawable.ic_pause_dark),
    Pdf(R.drawable.ic_doc_pdf, R.drawable.ic_doc_pdf_dark),
    Word(R.drawable.ic_doc_word, R.drawable.ic_doc_word_dark),
    Ppt(R.drawable.ic_doc_ppt, R.drawable.ic_doc_ppt_dark),
    Account(R.drawable.ic_account, R.drawable.ic_account_dark),
    Notifications(R.drawable.ic_notifications, R.drawable.ic_notifications_dark),
    Security(R.drawable.ic_security_lock, R.drawable.ic_security_lock_dark),
    Fingerprint(R.drawable.ic_fingerprint, R.drawable.ic_fingerprint_dark),
    Permissions(R.drawable.ic_permissions, R.drawable.ic_permissions_dark),
    FrameworkVersion(R.drawable.ic_version_framework, R.drawable.ic_version_framework_dark),
    AppVersion(R.drawable.ic_version_app, R.drawable.ic_version_app_dark),
    AgentConfig(R.drawable.ic_agent_config, R.drawable.ic_agent_config_dark),
    RuntimeStatus(R.drawable.ic_runtime_status, R.drawable.ic_runtime_status_dark),
    AppSettings(R.drawable.ic_app_settings, R.drawable.ic_app_settings_dark),
}

@Composable
internal fun KemoIcon(
    glyph: KemoGlyph,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
    enabled: Boolean = true,
) {
    val resource = if (LocalKemoDarkTheme.current) glyph.dark else glyph.light
    val color = if (enabled) tint else LocalContentColor.current
    val painter = if (color == Color.Unspecified) {
        rememberVectorPainter(LocalKemoIconPalette.current.vector(resource))
    } else {
        painterResource(resource)
    }
    Icon(painter, contentDescription, modifier, color)
}
