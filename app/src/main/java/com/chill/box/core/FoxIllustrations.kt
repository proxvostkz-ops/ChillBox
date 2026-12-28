package com.chill.box.core

import androidx.annotation.DrawableRes
import com.chill.box.R

// Explicit references keep the resource shrinker aware of every full-pose illustration.
@DrawableRes
internal fun FoxOutfit.portrait(pose: MascotPose): Int = when (this) {
    FoxOutfit.CLASSIC -> pose.resId
    FoxOutfit.BEATS -> when (pose) {
        MascotPose.GREETING -> R.drawable.fox_beats_greeting
        MascotPose.DAILY_BONUS -> R.drawable.fox_beats_daily_bonus
        MascotPose.WELL_DONE -> R.drawable.fox_beats_well_done
        MascotPose.TOUR -> R.drawable.fox_beats_tour
        MascotPose.HINT -> R.drawable.fox_beats_hint
        MascotPose.PLAY_INVITE -> R.drawable.fox_beats_play_invite
        MascotPose.NEXT_LEVEL -> R.drawable.fox_beats_next_level
        MascotPose.TRY_AGAIN -> R.drawable.fox_beats_try_again
        MascotPose.REWARD -> R.drawable.fox_beats_reward
        MascotPose.LOADING -> R.drawable.fox_beats_loading
        MascotPose.NOTIFICATION -> R.drawable.fox_beats_notification
        MascotPose.PAUSE -> R.drawable.fox_beats_pause
    }
    FoxOutfit.PROFESSOR -> when (pose) {
        MascotPose.GREETING -> R.drawable.fox_professor_greeting
        MascotPose.DAILY_BONUS -> R.drawable.fox_professor_daily_bonus
        MascotPose.WELL_DONE -> R.drawable.fox_professor_well_done
        MascotPose.TOUR -> R.drawable.fox_professor_tour
        MascotPose.HINT -> R.drawable.fox_professor_hint
        MascotPose.PLAY_INVITE -> R.drawable.fox_professor_play_invite
        MascotPose.NEXT_LEVEL -> R.drawable.fox_professor_next_level
        MascotPose.TRY_AGAIN -> R.drawable.fox_professor_try_again
        MascotPose.REWARD -> R.drawable.fox_professor_reward
        MascotPose.LOADING -> R.drawable.fox_professor_loading
        MascotPose.NOTIFICATION -> R.drawable.fox_professor_notification
        MascotPose.PAUSE -> R.drawable.fox_professor_pause
    }
    FoxOutfit.BUILDER -> when (pose) {
        MascotPose.GREETING -> R.drawable.fox_builder_greeting
        MascotPose.DAILY_BONUS -> R.drawable.fox_builder_daily_bonus
        MascotPose.WELL_DONE -> R.drawable.fox_builder_well_done
        MascotPose.TOUR -> R.drawable.fox_builder_tour
        MascotPose.HINT -> R.drawable.fox_builder_hint
        MascotPose.PLAY_INVITE -> R.drawable.fox_builder_play_invite
        MascotPose.NEXT_LEVEL -> R.drawable.fox_builder_next_level
        MascotPose.TRY_AGAIN -> R.drawable.fox_builder_try_again
        MascotPose.REWARD -> R.drawable.fox_builder_reward
        MascotPose.LOADING -> R.drawable.fox_builder_loading
        MascotPose.NOTIFICATION -> R.drawable.fox_builder_notification
        MascotPose.PAUSE -> R.drawable.fox_builder_pause
    }
    FoxOutfit.PIXEL -> when (pose) {
        MascotPose.GREETING -> R.drawable.fox_pixel_greeting
        MascotPose.DAILY_BONUS -> R.drawable.fox_pixel_daily_bonus
        MascotPose.WELL_DONE -> R.drawable.fox_pixel_well_done
        MascotPose.TOUR -> R.drawable.fox_pixel_tour
        MascotPose.HINT -> R.drawable.fox_pixel_hint
        MascotPose.PLAY_INVITE -> R.drawable.fox_pixel_play_invite
        MascotPose.NEXT_LEVEL -> R.drawable.fox_pixel_next_level
        MascotPose.TRY_AGAIN -> R.drawable.fox_pixel_try_again
        MascotPose.REWARD -> R.drawable.fox_pixel_reward
        MascotPose.LOADING -> R.drawable.fox_pixel_loading
        MascotPose.NOTIFICATION -> R.drawable.fox_pixel_notification
        MascotPose.PAUSE -> R.drawable.fox_pixel_pause
    }
    FoxOutfit.LAB -> when (pose) {
        MascotPose.GREETING -> R.drawable.fox_lab_greeting
        MascotPose.DAILY_BONUS -> R.drawable.fox_lab_daily_bonus
        MascotPose.WELL_DONE -> R.drawable.fox_lab_well_done
        MascotPose.TOUR -> R.drawable.fox_lab_tour
        MascotPose.HINT -> R.drawable.fox_lab_hint
        MascotPose.PLAY_INVITE -> R.drawable.fox_lab_play_invite
        MascotPose.NEXT_LEVEL -> R.drawable.fox_lab_next_level
        MascotPose.TRY_AGAIN -> R.drawable.fox_lab_try_again
        MascotPose.REWARD -> R.drawable.fox_lab_reward
        MascotPose.LOADING -> R.drawable.fox_lab_loading
        MascotPose.NOTIFICATION -> R.drawable.fox_lab_notification
        MascotPose.PAUSE -> R.drawable.fox_lab_pause
    }
    FoxOutfit.STEPPE -> when (pose) {
        MascotPose.GREETING -> R.drawable.fox_steppe_greeting
        MascotPose.DAILY_BONUS -> R.drawable.fox_steppe_daily_bonus
        MascotPose.WELL_DONE -> R.drawable.fox_steppe_well_done
        MascotPose.TOUR -> R.drawable.fox_steppe_tour
        MascotPose.HINT -> R.drawable.fox_steppe_hint
        MascotPose.PLAY_INVITE -> R.drawable.fox_steppe_play_invite
        MascotPose.NEXT_LEVEL -> R.drawable.fox_steppe_next_level
        MascotPose.TRY_AGAIN -> R.drawable.fox_steppe_try_again
        MascotPose.REWARD -> R.drawable.fox_steppe_reward
        MascotPose.LOADING -> R.drawable.fox_steppe_loading
        MascotPose.NOTIFICATION -> R.drawable.fox_steppe_notification
        MascotPose.PAUSE -> R.drawable.fox_steppe_pause
    }
    FoxOutfit.WINTER -> when (pose) {
        MascotPose.GREETING -> R.drawable.fox_winter_greeting
        MascotPose.DAILY_BONUS -> R.drawable.fox_winter_daily_bonus
        MascotPose.WELL_DONE -> R.drawable.fox_winter_well_done
        MascotPose.TOUR -> R.drawable.fox_winter_tour
        MascotPose.HINT -> R.drawable.fox_winter_hint
        MascotPose.PLAY_INVITE -> R.drawable.fox_winter_play_invite
        MascotPose.NEXT_LEVEL -> R.drawable.fox_winter_next_level
        MascotPose.TRY_AGAIN -> R.drawable.fox_winter_try_again
        MascotPose.REWARD -> R.drawable.fox_winter_reward
        MascotPose.LOADING -> R.drawable.fox_winter_loading
        MascotPose.NOTIFICATION -> R.drawable.fox_winter_notification
        MascotPose.PAUSE -> R.drawable.fox_winter_pause
    }
    FoxOutfit.MAYOR -> when (pose) {
        MascotPose.GREETING -> R.drawable.fox_mayor_greeting
        MascotPose.DAILY_BONUS -> R.drawable.fox_mayor_daily_bonus
        MascotPose.WELL_DONE -> R.drawable.fox_mayor_well_done
        MascotPose.TOUR -> R.drawable.fox_mayor_tour
        MascotPose.HINT -> R.drawable.fox_mayor_hint
        MascotPose.PLAY_INVITE -> R.drawable.fox_mayor_play_invite
        MascotPose.NEXT_LEVEL -> R.drawable.fox_mayor_next_level
        MascotPose.TRY_AGAIN -> R.drawable.fox_mayor_try_again
        MascotPose.REWARD -> R.drawable.fox_mayor_reward
        MascotPose.LOADING -> R.drawable.fox_mayor_loading
        MascotPose.NOTIFICATION -> R.drawable.fox_mayor_notification
        MascotPose.PAUSE -> R.drawable.fox_mayor_pause
    }
    FoxOutfit.ORBIT -> when (pose) {
        MascotPose.GREETING -> R.drawable.fox_orbit_greeting
        MascotPose.DAILY_BONUS -> R.drawable.fox_orbit_daily_bonus
        MascotPose.WELL_DONE -> R.drawable.fox_orbit_well_done
        MascotPose.TOUR -> R.drawable.fox_orbit_tour
        MascotPose.HINT -> R.drawable.fox_orbit_hint
        MascotPose.PLAY_INVITE -> R.drawable.fox_orbit_play_invite
        MascotPose.NEXT_LEVEL -> R.drawable.fox_orbit_next_level
        MascotPose.TRY_AGAIN -> R.drawable.fox_orbit_try_again
        MascotPose.REWARD -> R.drawable.fox_orbit_reward
        MascotPose.LOADING -> R.drawable.fox_orbit_loading
        MascotPose.NOTIFICATION -> R.drawable.fox_orbit_notification
        MascotPose.PAUSE -> R.drawable.fox_orbit_pause
    }
    FoxOutfit.SAMURAI -> when (pose) {
        MascotPose.GREETING -> R.drawable.fox_samurai_greeting
        MascotPose.DAILY_BONUS -> R.drawable.fox_samurai_daily_bonus
        MascotPose.WELL_DONE -> R.drawable.fox_samurai_well_done
        MascotPose.TOUR -> R.drawable.fox_samurai_tour
        MascotPose.HINT -> R.drawable.fox_samurai_hint
        MascotPose.PLAY_INVITE -> R.drawable.fox_samurai_play_invite
        MascotPose.NEXT_LEVEL -> R.drawable.fox_samurai_next_level
        MascotPose.TRY_AGAIN -> R.drawable.fox_samurai_try_again
        MascotPose.REWARD -> R.drawable.fox_samurai_reward
        MascotPose.LOADING -> R.drawable.fox_samurai_loading
        MascotPose.NOTIFICATION -> R.drawable.fox_samurai_notification
        MascotPose.PAUSE -> R.drawable.fox_samurai_pause
    }
    FoxOutfit.ROYAL -> when (pose) {
        MascotPose.GREETING -> R.drawable.fox_royal_greeting
        MascotPose.DAILY_BONUS -> R.drawable.fox_royal_daily_bonus
        MascotPose.WELL_DONE -> R.drawable.fox_royal_well_done
        MascotPose.TOUR -> R.drawable.fox_royal_tour
        MascotPose.HINT -> R.drawable.fox_royal_hint
        MascotPose.PLAY_INVITE -> R.drawable.fox_royal_play_invite
        MascotPose.NEXT_LEVEL -> R.drawable.fox_royal_next_level
        MascotPose.TRY_AGAIN -> R.drawable.fox_royal_try_again
        MascotPose.REWARD -> R.drawable.fox_royal_reward
        MascotPose.LOADING -> R.drawable.fox_royal_loading
        MascotPose.NOTIFICATION -> R.drawable.fox_royal_notification
        MascotPose.PAUSE -> R.drawable.fox_royal_pause
    }
}
