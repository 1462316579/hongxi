package com.example.myandroidapp.ui.icon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PeopleAlt
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun iconFor(name: String): ImageVector = when (name) {
    "arrow_back_rounded", "arrow_back", "back" -> Icons.AutoMirrored.Rounded.ArrowBack
    "chevron_right_rounded", "chevron_right" -> Icons.Rounded.ChevronRight
    "keyboard_arrow_down_rounded", "expand_more" -> Icons.Rounded.KeyboardArrowDown
    "close", "close_rounded" -> Icons.Rounded.Close
    "search_rounded", "search" -> Icons.Rounded.Search
    "refresh_rounded", "refresh" -> Icons.Rounded.Refresh
    "add_rounded", "add" -> Icons.Rounded.Add
    "check_rounded", "check" -> Icons.Rounded.Check
    "edit_rounded", "edit" -> Icons.Rounded.Edit
    "delete_outline", "delete_rounded", "delete" -> Icons.Outlined.Delete
    "share_rounded", "share" -> Icons.Rounded.Share
    "download_rounded", "download" -> Icons.Rounded.Download
    "settings_rounded", "settings" -> Icons.Rounded.Settings
    "notifications_rounded", "notifications" -> Icons.Rounded.Notifications
    "person_outline_rounded", "person_rounded", "person" -> Icons.Rounded.Person
    "people_alt_rounded", "group_rounded", "group" -> Icons.Rounded.PeopleAlt
    "favorite_border", "favorite_border_rounded" -> Icons.Outlined.FavoriteBorder
    "favorite_rounded", "favorite" -> Icons.Rounded.Favorite
    "star_outline", "star_border_rounded" -> Icons.Outlined.StarOutline
    "star_rounded", "star" -> Icons.Rounded.Star
    "bookmark_border_rounded" -> Icons.Outlined.BookmarkBorder
    "bookmark_rounded" -> Icons.Rounded.Bookmark
    "play_arrow_rounded", "play" -> Icons.Rounded.PlayArrow
    "pause_rounded", "pause" -> Icons.Rounded.Pause
    "skip_next_rounded", "skip_next" -> Icons.Rounded.SkipNext
    "skip_previous_rounded", "skip_previous" -> Icons.Rounded.SkipPrevious
    "play_circle_outline", "play_circle" -> Icons.Rounded.PlayCircleOutline
    "fullscreen_rounded", "fullscreen" -> Icons.Rounded.Fullscreen
    "fullscreen_exit_rounded", "fullscreen_exit" -> Icons.Rounded.FullscreenExit
    "lock_rounded", "lock" -> Icons.Rounded.Lock
    "lock_outline_rounded" -> Icons.Outlined.Lock
    "visibility_outlined", "visibility" -> Icons.Outlined.Visibility
    "visibility_off", "visibility_off_outlined" -> Icons.Outlined.VisibilityOff
    "swap_horiz_rounded", "swap_horiz" -> Icons.Rounded.SwapHoriz
    "tv_rounded", "tv" -> Icons.Rounded.Tv
    "live_tv_rounded", "live_tv" -> Icons.Rounded.LiveTv
    "theaters_rounded", "movie_rounded" -> Icons.Rounded.Theaters
    "menu_book_rounded", "book" -> Icons.AutoMirrored.Rounded.MenuBook
    "photo_library_outlined", "photo_library" -> Icons.Outlined.PhotoLibrary
    "photo_camera_outlined", "camera" -> Icons.Outlined.PhotoCamera
    "chat_bubble_outline_rounded", "chat" -> Icons.AutoMirrored.Rounded.Chat
    "playlist_play_rounded" -> Icons.AutoMirrored.Rounded.PlaylistPlay
    "calendar_month" -> Icons.Rounded.CalendarMonth
    "schedule_rounded", "schedule" -> Icons.Outlined.Schedule
    "history_rounded", "history" -> Icons.Rounded.History
    "brightness_6_rounded" -> Icons.Rounded.Brightness6
    "info_outline_rounded", "info" -> Icons.Outlined.Info
    "confirmation_number" -> Icons.Rounded.ConfirmationNumber
    "workspace_premium_rounded" -> Icons.Rounded.WorkspacePremium
    "workspace_premium_outlined" -> Icons.Outlined.WorkspacePremium
    "more_vert_rounded", "more_vert" -> Icons.Rounded.MoreVert
    "tune_rounded" -> Icons.Outlined.Tune
    "verified_rounded", "verified" -> Icons.Rounded.Verified
    "stars_rounded" -> Icons.Rounded.Star
    "send_rounded" -> Icons.AutoMirrored.Rounded.Send
    "logout_rounded" -> Icons.AutoMirrored.Rounded.Logout
    "login_rounded" -> Icons.AutoMirrored.Rounded.Login
    else -> Icons.Rounded.Info
}

@Composable
fun AppIcon(
    name: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    size: TextUnit = 24.sp,
) {
    Icon(
        imageVector = iconFor(name),
        contentDescription = contentDescription,
        modifier = modifier.size(size.value.dp),
        tint = tint
    )
}
