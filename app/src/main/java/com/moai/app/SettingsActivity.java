package com.moai.app;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import java.util.Locale;

public class SettingsActivity extends AppCompatActivity {

    private Store store;
    private Brain brain;

    private SeekBar sbTemp, sbTopP, sbMax;
    private TextView tvTemp, tvTopP, tvMax;
    private EditText etSys;
    private SwitchCompat swVoice, swEffects;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        brain = store.loadBrain();

        setContentView(R.layout.activity_settings);

        sbTemp = findViewById(R.id.sbTemp);
        sbTopP = findViewById(R.id.sbTopP);
        sbMax = findViewById(R.id.sbMax);
        tvTemp = findViewById(R.id.tvTemp);
        tvTopP = findViewById(R.id.tvTopP);
        tvMax = findViewById(R.id.tvMax);
        etSys = findViewById(R.id.etSys);
        swVoice = findViewById(R.id.swVoice);
        swEffects = findViewById(R.id.swEffects);

        sbTemp.setProgress((int) Math.round(brain.temperature * 100));
        sbTopP.setProgress((int) Math.round(brain.topP * 100));
        sbMax.setProgress(brain.maxTokens);
        etSys.setText(brain.systemPrompt);
        swVoice.setChecked(brain.voiceOn);
        swEffects.setChecked(brain.effectsOn);

        updateLabels();

        SeekBar.OnSeekBarChangeListener cl = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                updateLabels();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        };
        sbTemp.setOnSeekBarChangeListener(cl);
        sbTopP.setOnSeekBarChangeListener(cl);
        sbMax.setOnSeekBarChangeListener(cl);

        Button btnSave = findViewById(R.id.btnSave);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                brain.temperature = sbTemp.getProgress() / 100.0;
                brain.topP = sbTopP.getProgress() / 100.0;
                brain.maxTokens = Math.max(5, sbMax.getProgress());
                brain.systemPrompt = etSys.getText().toString().trim();
                brain.voiceOn = swVoice.isChecked();
                brain.effectsOn = swEffects.isChecked();
                store.saveBrain(brain);
                store.saveFlags(brain.voiceOn, brain.effectsOn);
                Toast.makeText(SettingsActivity.this, R.string.set_saved, Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void updateLabels() {
        tvTemp.setText(String.format(Locale.US, "%.2f", sbTemp.getProgress() / 100.0));
        tvTopP.setText(String.format(Locale.US, "%.2f", sbTopP.getProgress() / 100.0));
        tvMax.setText(String.valueOf(sbMax.getProgress()));
    }
}
