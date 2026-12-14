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
    return when (name) {
        // === maccms10-app (Lucide) mapping ===
        "tv_rounded", "live_tv_rounded" -> Lucide.Tv
        "radio_rounded" -> Lucide.Radio
        "auto_stories_rounded", "menu_book_rounded", "book_rounded", "import_contacts_rounded" -> Lucide.BookOpen
        "collections_bookmark_rounded", "chrome_reader_mode_rounded" -> Lucide.Book
        "group_rounded", "groups_rounded", "people_rounded" -> Lucide.UsersRound
        "person_rounded", "person_outline_rounded" -> Lucide.User
        "notifications_rounded", "notifications_none_rounded" -> Lucide.Bell
        "qr_code_scanner_rounded", "center_focus_strong_rounded", "qr_code_rounded" -> Lucide.ScanLine
        "dark_mode_rounded", "light_mode_rounded", "brightness_6_rounded" -> Lucide.Sun
        "movie_rounded", "smart_display_rounded", "slideshow_rounded" -> Lucide.Clapperboard
        "favorite_rounded" -> Lucide.Heart
        "favorite_border" -> Lucide.Heart
        "bookmark_rounded" -> Lucide.Bookmark
        "star_rounded" -> Lucide.Star
        "bookmark_border_rounded", "star_outline" -> Lucide.Star
        "card_giftcard_rounded" -> Lucide.Gift
        "download_rounded", "file_download_outlined" -> Lucide.Download
        "settings_rounded" -> Lucide.Settings
        "history_rounded" -> Lucide.History
        "search_rounded" -> Lucide.Search
        "lock_rounded", "lock_outline_rounded" -> Lucide.Lock
        "lock_open_rounded" -> Lucide.LockOpen
        "cast_rounded" -> Lucide.Cast
        "more_horiz_rounded", "more_vert_rounded" -> Lucide.Ellipsis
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
        "delete_outline_rounded", "delete_rounded" -> Lucide.Trash2
        "edit_rounded" -> Lucide.Pencil
        "info_outline_rounded" -> Lucide.Info
        "calendar_today_rounded", "calendar_month_rounded" -> Lucide.Calendar
        "photo_camera_outlined", "camera_alt_rounded" -> Lucide.Camera
        "image_rounded", "photo_rounded" -> Lucide.Image
        "visibility_rounded" -> Lucide.Eye
        "visibility_off_rounded" -> Lucide.EyeOff
        "logout_rounded" -> Lucide.LogOut
        "content_copy_rounded" -> Lucide.Copy
        "chat_bubble_outline_rounded", "chat_rounded" -> Lucide.MessageCircle
        "forum_rounded" -> Lucide.MessagesSquare
        "workspace_premium_outlined", "workspace_premium_rounded" -> Lucide.Crown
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
        "flash_off_rounded" -> Lucide.ZapOff
        "open_in_new_rounded" -> Lucide.ExternalLink
        "link_rounded" -> Lucide.Link
        "schedule_rounded" -> Lucide.Clock
        "mail_outline_rounded", "email_rounded" -> Lucide.Mail
        "location_on_rounded" -> Lucide.MapPin
        "language_rounded" -> Lucide.Globe
        "help_outline_rounded" -> Lucide.CircleHelp
        "warning_amber_rounded" -> Lucide.TriangleAlert
        "check_circle_rounded" -> Lucide.CircleCheck
        "cancel_rounded" -> Lucide.CircleX
        "do_not_disturb_on_rounded" -> Lucide.CircleMinus
        "cloud_download_rounded" -> Lucide.CloudDownload
        "cloud_upload_rounded" -> Lucide.CloudUpload
        "folder_rounded" -> Lucide.Folder
        "description_rounded" -> Lucide.FileText
        "picture_in_picture_alt_rounded" -> Lucide.PictureInPicture2
        "crop_landscape_rounded" -> Lucide.RectangleHorizontal
        "crop_portrait_rounded" -> Lucide.RectangleVertical
        "mic_rounded" -> Lucide.Mic
        "mic_off_rounded" -> Lucide.MicOff
        "volume_off_rounded" -> Lucide.VolumeX
        "volume_down_rounded" -> Lucide.Volume1
        "repeat_rounded" -> Lucide.Repeat
        "shuffle_rounded" -> Lucide.Shuffle
        "hd_rounded" -> Lucide.MonitorPlay
        "speed_rounded" -> Lucide.Gauge
        "subdirectory_arrow_right_rounded" -> Lucide.CornerDownRight
        "push_pin_rounded" -> Lucide.Pin
        "verified_rounded" -> Lucide.BadgeCheck
        "new_releases_rounded" -> Lucide.BadgeAlert
        "local_fire_department_rounded" -> Lucide.Flame
        "emoji_events_rounded" -> Lucide.Trophy
        "monetization_on_rounded" -> Lucide.Coins
        "receipt_long_rounded" -> Lucide.ReceiptText
        "account_balance_wallet_rounded" -> Lucide.Wallet
        "shopping_cart_rounded" -> Lucide.ShoppingCart
        "store_rounded" -> Lucide.Store
        "build_rounded" -> Lucide.Wrench
        "bug_report_rounded" -> Lucide.Bug
        "update_rounded" -> Lucide.RefreshCcw
        "system_update_rounded" -> Lucide.Download
        "palette_rounded" -> Lucide.Palette
        "translate_rounded" -> Lucide.Languages
        "wifi_rounded" -> Lucide.Wifi
        "bluetooth_rounded" -> Lucide.Bluetooth
        "qrcode_rounded" -> Lucide.QrCode
        "keyboard_arrow_down_rounded" -> Lucide.ChevronDown
        "keyboard_arrow_up_rounded" -> Lucide.ChevronUp
        "more_time_rounded" -> Lucide.ClockPlus
        "timer_rounded" -> Lucide.Timer
        "done_all_rounded" -> Lucide.CheckCheck
        "block_rounded" -> Lucide.Ban
        "flag_rounded" -> Lucide.Flag
        "star_half_rounded" -> Lucide.StarHalf
        "star_border_rounded" -> Lucide.Star
        "comment_rounded" -> Lucide.MessageSquare
        "alternate_email_rounded" -> Lucide.AtSign
        "dashboard_rounded" -> Lucide.LayoutDashboard
        "manage_accounts_rounded" -> Lucide.UserCog
        "person_add_rounded" -> Lucide.UserPlus
        "people_outline_rounded" -> Lucide.Users
        "notifications_active_rounded" -> Lucide.BellRing
        "notifications_off_rounded" -> Lucide.BellOff

        else -> Lucide.Circle
    }
}
