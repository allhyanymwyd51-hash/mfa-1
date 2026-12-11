package com.moai.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class WelcomeActivity extends AppCompatActivity {

    private Store store;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);

        if (store.hasProfile()) {
            goChat();
            return;
        }

        setContentView(R.layout.activity_welcome);

        final View logo = findViewById(R.id.logoRing);
        final TextView hello = findViewById(R.id.tvHello);
        final EditText etName = findViewById(R.id.etName);
        final EditText etAge = findViewById(R.id.etAge);
        final Button btnStart = findViewById(R.id.btnStart);
        final ParticleView particles = findViewById(R.id.particles);

        // entrance choreography
        logo.setScaleX(0f);
        logo.setScaleY(0f);
        logo.setAlpha(0f);
        hello.setAlpha(0f);
        hello.setTranslationY(24f);
        etName.setAlpha(0f);
        etName.setTranslationY(24f);
        etAge.setAlpha(0f);
        etAge.setTranslationY(24f);
        btnStart.setAlpha(0f);
        btnStart.setTranslationY(24f);

        particles.setRunning(true);

        logo.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(700)
                .setInterpolator(new OvershootInterpolator(1.4f)).start();
        hello.animate().alpha(1f).translationY(0f).setDuration(600).setStartDelay(250).start();
        etName.animate().alpha(1f).translationY(0f).setDuration(600).setStartDelay(400).start();
        etAge.animate().alpha(1f).translationY(0f).setDuration(600).setStartDelay(500).start();
        btnStart.animate().alpha(1f).translationY(0f).setDuration(600).setStartDelay(620).start();

        btnStart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = etName.getText().toString().trim();
                String age = etAge.getText().toString().trim();
                if (TextUtils.isEmpty(name)) {
                    etName.setError("قل لي اسمك");
                    etName.requestFocus();
                    return;
                }
                store.saveProfile(name, age);

                Brain brain = store.loadBrain();
                brain.name = name;
                brain.age = age;
                store.saveBrain(brain);

                Toast.makeText(WelcomeActivity.this, "أهلاً بك يا " + name + " 👋", Toast.LENGTH_SHORT).show();
                goChat();
            }
        });
    }

    private void goChat() {
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}
