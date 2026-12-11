package com.moai.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_MIC = 42;

    private Store store;
    private Brain brain;

    private RecyclerView rv;
    private EditText etInput;
    private ImageButton btnSend;
    private ImageButton btnMic;
    private ImageButton btnSettings;
    private LinearLayout typingBar;
    private ChatAdapter adapter;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextToSpeech tts;
    private boolean ttsReady = false;
    private SpeechRecognizer sr;
    private boolean listening = false;

    private final List<Msg> messages = new ArrayList<Msg>();

    private static class Msg {
        boolean fromUser;
        String text;
        Msg(boolean fromUser, String text) {
            this.fromUser = fromUser;
            this.text = text;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        brain = store.loadBrain();

        if (!store.hasProfile()) {
            startActivity(new Intent(this, WelcomeActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);

        rv = findViewById(R.id.rvChat);
        etInput = findViewById(R.id.etInput);
        btnSend = findViewById(R.id.btnSend);
        btnMic = findViewById(R.id.btnMic);
        btnSettings = findViewById(R.id.btnSettings);
        typingBar = findViewById(R.id.typingBar);

        ParticleView particles = findViewById(R.id.particles);
        particles.setRunning(brain.effectsOn);

        adapter = new ChatAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rv.setLayoutManager(lm);
        rv.setAdapter(adapter);

        TextView tvModel = findViewById(R.id.tvModel);
        tvModel.setText(Brain.MODEL_NAME + " " + Brain.MODEL_VERSION);

        String welcome;
        if (!brain.name.isEmpty()) {
            welcome = "أهلاً بك يا " + brain.name + " 👋 أنا " + Brain.MODEL_NAME + " " + Brain.MODEL_VERSION
                    + ".\nاكتب لي أو كلمني بالصوت.";
        } else {
            welcome = "أهلاً بك في " + Brain.MODEL_NAME + " " + Brain.MODEL_VERSION + ".";
        }
        addAi(welcome);

        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                send();
            }
        });

        etInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    send();
                    return true;
                }
                return false;
            }
        });

        btnMic.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMic();
            }
        });

        btnSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });

        initTts();
    }

    // ------------------------------------------------------------------
    // chat
    // ------------------------------------------------------------------

    private void send() {
        String text = etInput.getText().toString().trim();
        if (TextUtils.isEmpty(text)) return;
        etInput.setText("");
        messages.add(new Msg(true, text));
        adapter.notifyItemInserted(messages.size() - 1);
        scrollBottom();

        showTyping(true);
        int delay = 450 + (int) (Math.random() * 700);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                String answer = brain.respond(text);
                showTyping(false);
                addAi(answer);
                speak(answer);
            }
        }, delay);
    }

    private void addAi(String text) {
        messages.add(new Msg(false, text));
        adapter.notifyItemInserted(messages.size() - 1);
        scrollBottom();
    }

    private void scrollBottom() {
        if (messages.size() > 0) rv.scrollToPosition(messages.size() - 1);
    }

    private void showTyping(boolean show) {
        typingBar.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------
    // voice
    // ------------------------------------------------------------------

    private void initTts() {
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                ttsReady = status == TextToSpeech.SUCCESS;
                if (ttsReady) {
                    try {
                        int r = tts.setLanguage(new Locale("ar"));
                        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                            tts.setLanguage(Locale.getDefault());
                        }
                    } catch (Exception e) {
                        tts.setLanguage(Locale.US);
                    }
                    tts.setSpeechRate(0.95f);
                    tts.setPitch(1.0f);
                }
            }
        });
    }

    private void speak(String text) {
        if (tts == null || !ttsReady || !brain.voiceOn) return;
        try {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "moai-" + System.currentTimeMillis());
        } catch (Exception e) {
            // ignore
        }
    }

    private void toggleMic() {
        if (listening) {
            stopListening();
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        startListening();
    }

    private void startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "التعرف على الصوت غير متاح في هذا الجهاز", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            if (sr == null) {
                sr = SpeechRecognizer.createSpeechRecognizer(this);
                sr.setRecognitionListener(new Listener());
            }
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA");
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            listening = true;
            btnMic.setAlpha(0.6f);
            sr.startListening(intent);
            etInput.setHint("أسمعك… تكلم");
        } catch (Exception e) {
            listening = false;
            Toast.makeText(this, "تعذر تشغيل الميكروفون", Toast.LENGTH_SHORT).show();
        }
    }

    private void stopListening() {
        listening = false;
        btnMic.setAlpha(1f);
        etInput.setHint(R.string.chat_hint);
        if (sr != null) {
            try {
                sr.stopListening();
            } catch (Exception e) {
                // ignore
            }
        }
    }

    private class Listener implements RecognitionListener {
        @Override
        public void onReadyForSpeech(Bundle params) {
        }

        @Override
        public void onBeginningOfSpeech() {
        }

        @Override
        public void onRmsChanged(float rmsdB) {
        }

        @Override
        public void onBufferReceived(byte[] buffer) {
        }

        @Override
        public void onEndOfSpeech() {
        }

        @Override
        public void onError(int error) {
            listening = false;
            btnMic.setAlpha(1f);
            etInput.setHint(R.string.chat_hint);
        }

        @Override
        public void onResults(Bundle results) {
            listening = false;
            btnMic.setAlpha(1f);
            etInput.setHint(R.string.chat_hint);
            ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (list != null && !list.isEmpty()) {
                etInput.setText(list.get(0));
                etInput.setSelection(etInput.getText().length());
                send();
            }
        }

        @Override
        public void onPartialResults(Bundle partialResults) {
            ArrayList<String> list = partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (list != null && !list.isEmpty()) {
                etInput.setText(list.get(0));
            }
        }

        @Override
        public void onEvent(int eventType, Bundle params) {
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startListening();
            } else {
                Toast.makeText(this, R.string.perm_mic, Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (Exception e) {
                // ignore
            }
        }
        if (sr != null) {
            try {
                sr.destroy();
            } catch (Exception e) {
                // ignore
            }
        }
        super.onDestroy();
    }

    // ------------------------------------------------------------------
    // adapter
    // ------------------------------------------------------------------

    private class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        private static final int TYPE_USER = 1;
        private static final int TYPE_AI = 2;

        @Override
        public int getItemViewType(int position) {
            return messages.get(position).fromUser ? TYPE_USER : TYPE_AI;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LayoutInflater inf = LayoutInflater.from(parent.getContext());
            if (viewType == TYPE_USER) {
                return new UserHolder(inf.inflate(R.layout.item_message_user, parent, false));
            }
            return new AiHolder(inf.inflate(R.layout.item_message_ai, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            Msg m = messages.get(position);
            if (holder instanceof UserHolder) {
                ((UserHolder) holder).text.setText(m.text);
            } else {
                ((AiHolder) holder).text.setText(m.text);
            }
        }

        @Override
        public int getItemCount() {
            return messages.size();
        }
    }

    private static class UserHolder extends RecyclerView.ViewHolder {
        TextView text;

        UserHolder(View v) {
            super(v);
            text = v.findViewById(R.id.tvText);
        }
    }

    private static class AiHolder extends RecyclerView.ViewHolder {
        TextView text;

        AiHolder(View v) {
            super(v);
            text = v.findViewById(R.id.tvText);
        }
    }
}
