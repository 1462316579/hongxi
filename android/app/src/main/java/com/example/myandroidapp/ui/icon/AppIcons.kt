package com.example.myandroidapp.ui.icon

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.*

@Composable
fun AppIcon(
    name: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    size: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
) {
    val icon = appIconVector(name)
    if (size != androidx.compose.ui.unit.TextUnit.Unspecified) {
        Icon(icon, contentDescription = contentDescription, modifier = modifier.then(Modifier.size(size.value.dp)), tint = tint)
    } else {
        Icon(icon, contentDescription = contentDescription, modifier = modifier, tint = tint)
    }
}

fun appIconVector(name: String): ImageVector {
    val n = name.trim()
    return when (n) {
        // === maccms10-app (Lucide) mapping ===
        "tv_rounded" -> Lucide.Tv
        "live_tv_rounded", "radio_rounded" -> Lucide.Radio
        "menu_book_rounded", "import_contacts_rounded" -> Lucide.BookOpen
        "auto_stories_rounded", "book_rounded", "collections_bookmark_rounded", "chrome_reader_mode_rounded" -> Lucide.Book
        "group_rounded", "groups_rounded", "people_rounded", "people_alt_rounded", "group_outlined" -> Lucide.UsersRound
        "person_rounded", "person_outline_rounded" -> Lucide.User
        "notifications_rounded", "notifications_none_rounded" -> Lucide.Bell
        "qr_code_scanner_rounded", "center_focus_strong_rounded", "qr_code_rounded" -> Lucide.ScanLine
        "dark_mode_rounded", "light_mode_rounded", "brightness_6_rounded" -> Lucide.Sun
        "movie_rounded", "smart_display_rounded", "slideshow_rounded" -> Lucide.Clapperboard
        "bookmark_rounded", "bookmark_border_rounded" -> Lucide.Bookmark
        "favorite_rounded", "favorite_border_rounded", "favorite_border" -> Lucide.Heart
        "star_rounded", "star_outline", "star_border_rounded", "star_half_rounded" -> Lucide.Star
        "card_giftcard_rounded" -> Lucide.Gift
        "download_rounded", "file_download_outlined" -> Lucide.Download
        "settings_rounded" -> Lucide.Settings
        "history_rounded" -> Lucide.History
        "search_rounded" -> Lucide.Search
        "lock_rounded", "lock_outline_rounded" -> Lucide.Lock
        "lock_open_rounded" -> Lucide.LockOpen
        "cast_rounded" -> Lucide.Cast
        "more_horiz_rounded", "more_vert_rounded" -> Lucide.Ellipsis
        "menu_rounded" -> Lucide.Menu
        "settings_outlined" -> Lucide.Settings
        "play_arrow_rounded", "play_circle_filled_rounded" -> Lucide.Play
        "pause_rounded" -> Lucide.Pause
        "fullscreen_rounded" -> Lucide.Maximize
        "fullscreen_exit_rounded" -> Lucide.Minimize
        "chevron_right_rounded" -> Lucide.ChevronRight
        "chevron_left_rounded" -> Lucide.ChevronLeft
        "arrow_back_rounded", "arrow_back_ios_new_rounded" -> Lucide.ChevronLeft
        "skip_next_rounded" -> Lucide.SkipForward
        "skip_previous_rounded" -> Lucide.SkipBack
        "refresh_rounded" -> Lucide.RotateCw
        "subtitles_off_rounded" -> Lucide.MessageSquareOff
        "subtitles_rounded" -> Lucide.MessageSquareMore
        "tune_rounded" -> Lucide.SlidersHorizontal
        "local_offer_rounded", "sell_rounded" -> Lucide.Tag
        "thumb_up_alt_outlined", "thumb_up_rounded" -> Lucide.ThumbsUp
        "share_rounded" -> Lucide.Share2
        "send_rounded" -> Lucide.Send
        "send_horizontal_rounded" -> Lucide.SendHorizontal
        "close_rounded" -> Lucide.X
        "arrow_upward_rounded" -> Lucide.ArrowUp
        "arrow_downward_rounded" -> Lucide.ArrowDown
        "swap_vert_rounded", "filter_list_rounded", "sort_rounded" -> Lucide.ArrowUpDown
        "playlist_play_rounded", "queue_music_rounded" -> Lucide.ListVideo
        "error_outline_rounded" -> Lucide.CircleAlert
        "account_circle_rounded" -> Lucide.CircleUserRound
        "wb_sunny_rounded" -> Lucide.SunMedium
        "volume_up_rounded" -> Lucide.Volume2
        "fast_forward_rounded" -> Lucide.FastForward
        "fast_rewind_rounded" -> Lucide.Rewind
        "battery_charging_full_rounded" -> Lucide.BatteryCharging
        "battery_full_rounded" -> Lucide.BatteryFull
        "battery_0_bar_rounded" -> Lucide.Battery
        "battery_2_bar_rounded", "battery_4_bar_rounded" -> Lucide.BatteryMedium

        // common app icons mapped to lucide
        "home_rounded" -> Lucide.House
        "add_rounded" -> Lucide.Plus
        "check_rounded" -> Lucide.Check
        "delete_outline_rounded", "delete_rounded", "delete_outline", "delete" -> Lucide.Trash2
        "edit_rounded" -> Lucide.Pencil
        "info_outline_rounded" -> Lucide.Info
        "calendar_today_rounded", "calendar_month_rounded", "calendar_today_outlined", "calendar_month" -> Lucide.Calendar
        "photo_camera_outlined", "camera_alt_rounded" -> Lucide.Camera
        "image_rounded", "photo_rounded" -> Lucide.Image
        "visibility_rounded" -> Lucide.Eye
        "visibility_off_rounded" -> Lucide.EyeOff
        "logout_rounded" -> Lucide.LogOut
        "content_copy_rounded" -> Lucide.Copy
        "chat_bubble_outline_rounded", "chat_rounded" -> Lucide.MessageCircle
        "forum_rounded" -> Lucide.MessageSquare
        "workspace_premium_outlined", "workspace_premium_rounded" -> Lucide.Crown
        "stars_rounded" -> Lucide.Star
        "theaters_rounded" -> Lucide.Clapperboard
        "photo_library_outlined", "photo_library_rounded" -> Lucide.Image

        "confirmation_number", "confirmation_number_outlined", "confirmation_number_rounded" -> Lucide.Tag
        "close" -> Lucide.X
        "play_circle_outline", "play_circle_outline_rounded" -> Lucide.CirclePlay
        "security_rounded", "shield_rounded" -> Lucide.Shield
        "phone_android_rounded", "smartphone_rounded" -> Lucide.Smartphone
        "grid_view_rounded" -> Lucide.LayoutGrid
        "view_list_rounded", "list_rounded" -> Lucide.List
        "category_rounded" -> Lucide.LayoutGrid
        "videocam_rounded", "video_library_rounded" -> Lucide.Video
        "reply_rounded" -> Lucide.Reply
        "swap_horiz_rounded" -> Lucide.ArrowLeftRight
        "bolt_rounded" -> Lucide.Zap
        "south_rounded" -> Lucide.ArrowDown
        "north_rounded" -> Lucide.ArrowUp
        "remove_rounded" -> Lucide.Minus
        "expand_more_rounded" -> Lucide.ChevronDown
        "expand_less_rounded" -> Lucide.ChevronUp
        "flash_on_rounded" -> Lucide.Zap
        "flash_off_rounded" -> Lucide.Zap
        "open_in_new_rounded" -> Lucide.ExternalLink
        "link_rounded" -> Lucide.Link
        "schedule_rounded" -> Lucide.Clock
        "mail_outline_rounded", "email_rounded" -> Lucide.Mail
        "location_on_rounded" -> Lucide.MapPin
        "language_rounded" -> Lucide.Globe
        "help_outline_rounded" -> Lucide.Info
        "warning_amber_rounded" -> Lucide.CircleAlert
        "check_circle_rounded" -> Lucide.CircleCheck
        "cancel_rounded" -> Lucide.CircleAlert
        "do_not_disturb_on_rounded" -> Lucide.Circle
        "cloud_download_rounded" -> Lucide.Download
        "cloud_upload_rounded" -> Lucide.Upload
        "folder_rounded" -> Lucide.Folder
        "description_rounded" -> Lucide.FileText
        "picture_in_picture_alt_rounded" -> Lucide.PictureInPicture2
        "crop_landscape_rounded" -> Lucide.Square
        "crop_portrait_rounded" -> Lucide.Square
        "mic_rounded" -> Lucide.Mic
        "mic_off_rounded" -> Lucide.Mic
        "volume_off_rounded" -> Lucide.Volume2
        "volume_down_rounded" -> Lucide.Volume2
        "repeat_rounded" -> Lucide.Repeat
        "shuffle_rounded" -> Lucide.Shuffle
        "hd_rounded" -> Lucide.MonitorPlay
        "speed_rounded" -> Lucide.Gauge
        "subdirectory_arrow_right_rounded" -> Lucide.ArrowDownRight
        "push_pin_rounded" -> Lucide.Pin
        "verified_rounded" -> Lucide.CircleCheck
        "new_releases_rounded" -> Lucide.CircleAlert
        "local_fire_department_rounded" -> Lucide.Flame
        "emoji_events_rounded" -> Lucide.Trophy
        "monetization_on_rounded" -> Lucide.Coins
        "receipt_long_rounded" -> Lucide.Receipt
        "account_balance_wallet_rounded" -> Lucide.Wallet
        "shopping_cart_rounded" -> Lucide.Store
        "store_rounded" -> Lucide.Store
        "build_rounded" -> Lucide.Wrench
        "bug_report_rounded" -> Lucide.Bug
        "update_rounded" -> Lucide.RotateCw
        "system_update_rounded" -> Lucide.Download
        "palette_rounded" -> Lucide.Palette
        "translate_rounded" -> Lucide.Languages
        "wifi_rounded" -> Lucide.Wifi
        "bluetooth_rounded" -> Lucide.Bluetooth
        "qrcode_rounded" -> Lucide.QrCode
        "keyboard_arrow_down_rounded" -> Lucide.ChevronDown
        "keyboard_arrow_up_rounded" -> Lucide.ChevronUp
        "more_time_rounded" -> Lucide.Clock
        "timer_rounded" -> Lucide.Timer
        "done_all_rounded" -> Lucide.CheckCheck
        "block_rounded" -> Lucide.Ban
        "flag_rounded" -> Lucide.Flag
        "star_rate_rounded" -> Lucide.Star
        "comment_rounded" -> Lucide.MessageSquare
        "alternate_email_rounded" -> Lucide.AtSign
        "dashboard_rounded" -> Lucide.LayoutGrid
        "manage_accounts_rounded" -> Lucide.User
        "person_add_rounded" -> Lucide.UserPlus
        "people_outline_rounded" -> Lucide.UsersRound
        "notifications_active_rounded" -> Lucide.Bell
        "notifications_off_rounded" -> Lucide.BellOff

        else -> when {
            n.contains("play_arrow") || n.contains("play_circle") || n == "play" -> Lucide.Play
            n.contains("pause") -> Lucide.Pause
            n.contains("arrow_back") || n.contains("chevron_left") || n.contains("navigate_before") -> Lucide.ChevronLeft
            n.contains("chevron_right") || n.contains("navigate_next") || n.contains("arrow_forward") -> Lucide.ChevronRight
            n.contains("search") -> Lucide.Search
            n.contains("close") || n.contains("clear") -> Lucide.X
            n.contains("delete") || n.contains("trash") -> Lucide.Trash2
            n.contains("share") -> Lucide.Share2
            n.contains("settings") -> Lucide.Settings
            n.contains("download") -> Lucide.Download
            n.contains("refresh") -> Lucide.RotateCw
            n.contains("favorite") || n.contains("heart") -> Lucide.Heart
            n.contains("bookmark") -> Lucide.Bookmark
            n.contains("star") -> Lucide.Star
            n.contains("person") || n.contains("account") -> Lucide.User
            n.contains("people") || n.contains("group") -> Lucide.UsersRound
            n.contains("lock_open") || n.contains("unlock") -> Lucide.LockOpen
            n.contains("lock") -> Lucide.Lock
            n.contains("calendar") || n.contains("schedule") -> Lucide.Calendar
            n.contains("chat") || n.contains("comment") || n.contains("forum") -> Lucide.MessageCircle
            n.contains("notification") || n.contains("bell") -> Lucide.Bell
            n.contains("home") -> Lucide.House
            n.contains("add") -> Lucide.Plus
            n.contains("check") -> Lucide.Check
            n.contains("edit") || n.contains("create") -> Lucide.Pencil
            n.contains("info") -> Lucide.Info
            n.contains("movie") || n.contains("theaters") || n.contains("slideshow") -> Lucide.Clapperboard
            n.contains("live") -> Lucide.Radio
            n.contains("tv") -> Lucide.Tv
            n.contains("book") || n.contains("menu_book") || n.contains("import_contacts") -> Lucide.BookOpen
            n.contains("photo") || n.contains("image") -> Lucide.Image
            n.contains("camera") -> Lucide.Camera
            n.contains("phone") || n.contains("smartphone") -> Lucide.Smartphone
            n.contains("more_vert") || n.contains("more_horiz") -> Lucide.Ellipsis
            n.contains("visibility_off") -> Lucide.EyeOff
            n.contains("visibility") -> Lucide.Eye
            n.contains("send") -> Lucide.Send
            n.contains("thumb_up") || n.contains("like") -> Lucide.ThumbsUp
            n.contains("history") -> Lucide.History
            n.contains("fullscreen_exit") -> Lucide.Minimize
            n.contains("fullscreen") -> Lucide.Maximize
            n.contains("volume") -> Lucide.Volume2
            n.contains("skip_next") -> Lucide.SkipForward
            n.contains("skip_previous") -> Lucide.SkipBack
            n.contains("subtitles") -> Lucide.MessageSquareMore
            n.contains("tune") || n.contains("filter") || n.contains("sort") -> Lucide.SlidersHorizontal
            n.contains("swap") -> Lucide.ArrowLeftRight
            n.contains("qr") || n.contains("scan") -> Lucide.ScanLine
            n.contains("dark_mode") || n.contains("light_mode") || n.contains("brightness") -> Lucide.Sun
            n.contains("gift") -> Lucide.Gift
            n.contains("crown") || n.contains("premium") || n.contains("workspace") -> Lucide.Crown
            n.contains("copy") -> Lucide.Copy
            n.contains("logout") -> Lucide.LogOut
            n.contains("location") -> Lucide.MapPin
            n.contains("warning") -> Lucide.CircleAlert
            n.contains("error") -> Lucide.CircleAlert
            else -> Lucide.Circle
        }
    }
}
