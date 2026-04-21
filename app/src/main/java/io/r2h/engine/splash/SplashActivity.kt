package io.r2h.engine.splash

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import io.r2h.engine.MainActivity
import io.r2h.engine.R

/**
 * Branded splash screen for R2H NEXUS.
 *
 * Animation timeline (all times relative to activity start):
 *   0    ms  — star field fades in
 *   0    ms  — glow ring fades + scales in
 *  150   ms  — brain icon scales in with overshoot
 *  400   ms  — "R2H" title drops in from above + alpha
 *  600   ms  — "NEXUS" subtitle rises in from below + alpha
 *  700   ms  — lightning flash (blue tint overlay, 2 flashes)
 *  900   ms  — brain icon starts pulsing glow loop
 * 1100   ms  — tagline fades + slides up
 * 2400   ms  — everything fades out
 * 2700   ms  — launch MainActivity, finish()
 */
class SplashActivity : AppCompatActivity() {

    private lateinit var starField: StarFieldView
    private lateinit var ivGlowRing: ImageView
    private lateinit var ivBrain: ImageView
    private lateinit var tvR2h: TextView
    private lateinit var tvNexus: TextView
    private lateinit var tvTagline: TextView
    private lateinit var vLightningFlash: View

    private var launched = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Immersive full-screen — hide status bar + nav bar
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )

        setContentView(R.layout.activity_splash)

        starField      = findViewById(R.id.star_field)
        ivGlowRing     = findViewById(R.id.iv_glow_ring)
        ivBrain        = findViewById(R.id.iv_brain)
        tvR2h          = findViewById(R.id.tv_r2h)
        tvNexus        = findViewById(R.id.tv_nexus)
        tvTagline      = findViewById(R.id.tv_tagline)
        vLightningFlash = findViewById(R.id.v_lightning_flash)

        runAnimationSequence()
    }

    private fun runAnimationSequence() {

        // ── Stage 0: Star field + glow ring appear ────────────────────────────
        val starFadeIn = ObjectAnimator.ofFloat(starField, View.ALPHA, 0f, 1f).apply {
            duration = 800
            interpolator = DecelerateInterpolator()
        }
        val ringFadeIn = ObjectAnimator.ofFloat(ivGlowRing, View.ALPHA, 0f, 0.7f).apply {
            duration = 700
            interpolator = DecelerateInterpolator()
        }
        val ringScaleX = ObjectAnimator.ofFloat(ivGlowRing, View.SCALE_X, 0.6f, 1f).apply {
            duration = 700
            interpolator = DecelerateInterpolator()
        }
        val ringScaleY = ObjectAnimator.ofFloat(ivGlowRing, View.SCALE_Y, 0.6f, 1f).apply {
            duration = 700
            interpolator = DecelerateInterpolator()
        }

        // ── Stage 1: Brain icon scales in with overshoot (starts at 150ms) ───
        val brainAlpha = ObjectAnimator.ofFloat(ivBrain, View.ALPHA, 0f, 1f).apply {
            duration = 550
            startDelay = 150
            interpolator = DecelerateInterpolator(1.5f)
        }
        val brainScaleX = ObjectAnimator.ofFloat(ivBrain, View.SCALE_X, 0.35f, 1f).apply {
            duration = 650
            startDelay = 150
            interpolator = OvershootInterpolator(1.6f)
        }
        val brainScaleY = ObjectAnimator.ofFloat(ivBrain, View.SCALE_Y, 0.35f, 1f).apply {
            duration = 650
            startDelay = 150
            interpolator = OvershootInterpolator(1.6f)
        }

        // ── Stage 2: "R2H" drops from above (400ms) ──────────────────────────
        val r2hAlpha = ObjectAnimator.ofFloat(tvR2h, View.ALPHA, 0f, 1f).apply {
            duration = 500
            startDelay = 400
            interpolator = DecelerateInterpolator()
        }
        val r2hTransY = ObjectAnimator.ofFloat(tvR2h, View.TRANSLATION_Y, -60f, 0f).apply {
            duration = 550
            startDelay = 400
            interpolator = DecelerateInterpolator(2f)
        }

        // ── Stage 3: "NEXUS" rises from below (600ms) ────────────────────────
        val nexusAlpha = ObjectAnimator.ofFloat(tvNexus, View.ALPHA, 0f, 1f).apply {
            duration = 500
            startDelay = 600
            interpolator = DecelerateInterpolator()
        }
        val nexusTransY = ObjectAnimator.ofFloat(tvNexus, View.TRANSLATION_Y, 30f, 0f).apply {
            duration = 500
            startDelay = 600
            interpolator = OvershootInterpolator(1.2f)
        }

        // ── Stage 4: Lightning flash (2 quick flashes at 700ms) ──────────────
        val flash1In = ObjectAnimator.ofFloat(vLightningFlash, View.ALPHA, 0f, 0.18f).apply {
            duration = 60
            startDelay = 700
        }
        val flash1Out = ObjectAnimator.ofFloat(vLightningFlash, View.ALPHA, 0.18f, 0f).apply {
            duration = 80
            startDelay = 760
        }
        val flash2In = ObjectAnimator.ofFloat(vLightningFlash, View.ALPHA, 0f, 0.12f).apply {
            duration = 55
            startDelay = 870
        }
        val flash2Out = ObjectAnimator.ofFloat(vLightningFlash, View.ALPHA, 0.12f, 0f).apply {
            duration = 120
            startDelay = 925
        }

        // ── Stage 5: Brain continuous pulse (after scale-in) ─────────────────
        val brainPulse = ValueAnimator.ofFloat(1f, 1.06f, 1f).apply {
            duration = 2200
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            startDelay = 900
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                val v = anim.animatedValue as Float
                ivBrain.scaleX = v
                ivBrain.scaleY = v
            }
        }

        // Glow ring slow pulse
        val ringPulse = ValueAnimator.ofFloat(0.7f, 1f, 0.7f).apply {
            duration = 2400
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            startDelay = 700
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                ivGlowRing.alpha = anim.animatedValue as Float
            }
        }

        // ── Stage 6: Tagline slides up + fades in (1100ms) ───────────────────
        val taglineAlpha = ObjectAnimator.ofFloat(tvTagline, View.ALPHA, 0f, 1f).apply {
            duration = 600
            startDelay = 1100
            interpolator = DecelerateInterpolator()
        }
        val taglineTransY = ObjectAnimator.ofFloat(tvTagline, View.TRANSLATION_Y, 35f, 0f).apply {
            duration = 600
            startDelay = 1100
            interpolator = DecelerateInterpolator(1.5f)
        }

        // ── Stage 7: Exit — fade everything out at 2400ms ────────────────────
        val exitAlpha = ObjectAnimator.ofFloat(
            window.decorView, View.ALPHA, 1f, 0f
        ).apply {
            duration = 380
            startDelay = 2400
            interpolator = AccelerateDecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    launchMain()
                }
            })
        }

        // ── Build and start the full set ─────────────────────────────────────
        val mainSet = AnimatorSet().apply {
            playTogether(
                starFadeIn, ringFadeIn, ringScaleX, ringScaleY,
                brainAlpha, brainScaleX, brainScaleY,
                r2hAlpha, r2hTransY,
                nexusAlpha, nexusTransY,
                flash1In, flash1Out, flash2In, flash2Out,
                brainPulse, ringPulse,
                taglineAlpha, taglineTransY,
                exitAlpha,
            )
        }
        mainSet.start()
    }

    private fun launchMain() {
        if (launched) return
        launched = true
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        startActivity(intent)
        window.decorView.alpha = 1f  // reset for system transitions
        finish()
        overridePendingTransition(android.R.anim.fade_in, 0)
    }

    override fun onBackPressed() {
        // Suppress back-press during splash
    }
}

