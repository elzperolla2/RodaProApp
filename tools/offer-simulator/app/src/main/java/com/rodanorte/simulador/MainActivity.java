package com.rodanorte.simulador;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;
import java.util.Random;

/**
 * Simulador de card de plataforma para testar o leitor/robô do RodaNorte.
 * Cada flavor (Alfa/Beta/Gama/Delta/Omega) tem um package Android diferente,
 * permitindo cadastrar várias "plataformas" pelo painel sem acesso ao app real.
 */
public class MainActivity extends Activity {

    private static final String[] BRANDS = {
            "URBANO NORTE", "CIDADE MOBILE", "RÁPIDO LOCAL", "TAXI JIPA",
            "VAI BEM", "MOVI JIPA", "CENTRAL DO CARRO", "APP DO BAIRRO"
    };
    private static final String[] ORIGINS = {
            "Av. Brasil, 1200 - Nova Brasília",
            "R. Maringá, 1622 - Nova Brasília",
            "Av. São Paulo, 585 - Centro",
            "R. Dr. Antônio Lázaro de Moura, 578 - Jardim dos Migrantes",
            "Av. dos Imigrantes, 300 - Casa Preta",
            "R. Mis. Gunnar Vingren, 1569 - Nova Brasília"
    };
    private static final String[] DESTINATIONS = {
            "R. Amazonas, 240 - Centro",
            "Av. Jorge Teixeira, 3300 - Jardim dos Migrantes",
            "R. Adeildo Moreira, 2572 - Valparaíso",
            "Av. Transcontinental, 900 - Dom Bosco",
            "R. Rio Madeira, 77 - São Pedro",
            "Av. Canaã, 450 - Primavera"
    };
    private static final String[] PAYMENTS = {"Dinheiro", "Pix", "Cartão", "Saldo"};
    private static final String[] PASSENGERS = {
            "João Silva", "Maria Souza", "Carlos Pereira", "Ana Lima", "Pedro Rocha"
    };

    private final Random random = new Random();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextView brandView;
    private TextView fareView;
    private TextView pickupView;
    private TextView tripView;
    private TextView statusView;
    private TextView metaView;
    private TextView passengerView;
    private LinearLayout offerActions;
    private LinearLayout acceptedActions;
    private LinearLayout chatActions;
    private EditText chatInput;
    private CheckBox batteryToggle;
    private String passengerName;

    private String brand;
    private double fare;
    private double pickupKm;
    private double tripKm;
    private int minutes;
    private String origin;
    private String destination;
    private String payment;
    private boolean accepted;
    private boolean batteryRunning;

    private final Runnable batteryTick = new Runnable() {
        @Override
        public void run() {
            if (!batteryRunning) return;
            if (accepted) {
                randomizeOffer();
                showOffer();
            } else {
                showAccepted();
            }
            handler.postDelayed(this, 12000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        randomizeOffer();
        setContentView(buildUi());
        showOffer();
    }

    @Override
    protected void onDestroy() {
        batteryRunning = false;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(11, 16, 33));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        scroll.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView simulator = new TextView(this);
        simulator.setText("SIMULADOR DE CARD • BATERIA DE TESTE");
        simulator.setTextColor(Color.rgb(245, 184, 0));
        simulator.setTextSize(11);
        simulator.setTypeface(Typeface.DEFAULT_BOLD);
        simulator.setGravity(Gravity.CENTER);
        root.addView(simulator);

        TextView hint = new TextView(this);
        hint.setText("Package fixo do flavor • plataforma/oferta aleatórias");
        hint.setTextColor(Color.rgb(139, 147, 176));
        hint.setTextSize(11);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.bottomMargin = dp(18);
        root.addView(hint, hintLp);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(18));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.rgb(29, 35, 48));
        cardBg.setCornerRadius(dp(20));
        cardBg.setStroke(dp(1), Color.rgb(45, 55, 78));
        card.setBackground(cardBg);
        root.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        brandView = new TextView(this);
        brandView.setTextColor(Color.WHITE);
        brandView.setTextSize(22);
        brandView.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(brandView);

        fareView = new TextView(this);
        fareView.setTextColor(Color.WHITE);
        fareView.setTextSize(38);
        fareView.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams fareLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fareLp.topMargin = dp(6);
        card.addView(fareView, fareLp);

        statusView = new TextView(this);
        statusView.setTextColor(Color.rgb(37, 211, 102));
        statusView.setTextSize(16);
        statusView.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(4);
        card.addView(statusView, statusLp);

        metaView = new TextView(this);
        metaView.setTextColor(Color.rgb(180, 190, 215));
        metaView.setTextSize(14);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metaLp.topMargin = dp(8);
        card.addView(metaView, metaLp);

        passengerView = new TextView(this);
        passengerView.setTextColor(Color.rgb(245, 184, 0));
        passengerView.setTextSize(15);
        passengerView.setTypeface(Typeface.DEFAULT_BOLD);
        passengerView.setVisibility(View.GONE);
        LinearLayout.LayoutParams passengerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        passengerLp.topMargin = dp(6);
        card.addView(passengerView, passengerLp);

        pickupView = new TextView(this);
        pickupView.setTextColor(Color.WHITE);
        pickupView.setTextSize(17);
        pickupView.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams pickupLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pickupLp.topMargin = dp(15);
        card.addView(pickupView, pickupLp);

        tripView = new TextView(this);
        tripView.setTextColor(Color.WHITE);
        tripView.setTextSize(17);
        tripView.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams tripLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tripLp.topMargin = dp(10);
        card.addView(tripView, tripLp);

        offerActions = new LinearLayout(this);
        offerActions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams offerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        offerLp.topMargin = dp(22);
        card.addView(offerActions, offerLp);

        Button decline = actionButton("Recusar", Color.rgb(51, 58, 78), Color.WHITE);
        decline.setOnClickListener(v -> {
            statusView.setText("Oferta recusada");
            randomizeOffer();
            handler.postDelayed(() -> {
                showOffer();
            }, 700L);
        });
        offerActions.addView(decline, weighted());

        Button accept = actionButton("Aceitar", Color.rgb(34, 197, 94), Color.rgb(7, 19, 11));
        accept.setOnClickListener(v -> showAccepted());
        offerActions.addView(accept, weightedWithStart());

        acceptedActions = new LinearLayout(this);
        acceptedActions.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams acceptedLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        acceptedLp.topMargin = dp(18);
        card.addView(acceptedActions, acceptedLp);

        Button arrived = actionButton("Cheguei ao local", Color.rgb(245, 184, 0), Color.rgb(10, 13, 20));
        acceptedActions.addView(arrived, matchWrap());
        Button start = actionButton("Iniciar viagem", Color.rgb(34, 197, 94), Color.rgb(7, 19, 11));
        start.setOnClickListener(v -> statusView.setText("Viagem em andamento"));
        acceptedActions.addView(start, matchWrapTop());
        Button cancel = actionButton("Cancelar viagem", Color.rgb(51, 58, 78), Color.WHITE);
        cancel.setOnClickListener(v -> {
            randomizeOffer();
            showOffer();
        });
        acceptedActions.addView(cancel, matchWrapTop());
        Button chat = actionButton("Chat", Color.rgb(59, 130, 246), Color.WHITE);
        chat.setOnClickListener(v -> {
            acceptedActions.setVisibility(View.GONE);
            chatActions.setVisibility(View.VISIBLE);
        });
        acceptedActions.addView(chat, matchWrapTop());

        chatActions = new LinearLayout(this);
        chatActions.setOrientation(LinearLayout.VERTICAL);
        chatActions.setVisibility(View.GONE);
        LinearLayout.LayoutParams chatLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chatLp.topMargin = dp(18);
        card.addView(chatActions, chatLp);

        TextView chatTitle = new TextView(this);
        chatTitle.setText("Chat com o passageiro");
        chatTitle.setTextColor(Color.WHITE);
        chatTitle.setTextSize(15);
        chatTitle.setTypeface(Typeface.DEFAULT_BOLD);
        chatActions.addView(chatTitle, matchWrap());

        chatInput = new EditText(this);
        chatInput.setHint("Escreva uma mensagem");
        chatInput.setTextColor(Color.WHITE);
        chatInput.setHintTextColor(Color.rgb(139, 147, 176));
        chatInput.setBackgroundColor(Color.rgb(30, 41, 59));
        chatInput.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.topMargin = dp(8);
        chatActions.addView(chatInput, inputLp);

        Button send = actionButton("Enviar", Color.rgb(34, 197, 94), Color.rgb(7, 19, 11));
        send.setOnClickListener(v -> {
            String text = chatInput.getText().toString().trim();
            statusView.setText(text.isEmpty() ? "Mensagem vazia" : "Mensagem enviada: " + text);
            chatInput.setText("");
            chatActions.setVisibility(View.GONE);
            acceptedActions.setVisibility(View.VISIBLE);
        });
        chatActions.addView(send, matchWrapTop());

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams controlsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        controlsLp.topMargin = dp(22);
        root.addView(controls, controlsLp);

        Button next = actionButton("Sortear nova oferta", Color.rgb(99, 102, 241), Color.WHITE);
        next.setOnClickListener(v -> {
            randomizeOffer();
            showOffer();
        });
        controls.addView(next, matchWrap());

        Button good = actionButton("Oferta boa (teste robô)", Color.rgb(245, 184, 0), Color.rgb(10, 13, 20));
        good.setOnClickListener(v -> {
            brand = "URBANO NORTE";
            fare = 30.0;
            pickupKm = 0.5;
            tripKm = 6.0;
            minutes = 12;
            origin = "Av. Brasil, 1200 - Nova Brasília";
            destination = "R. Amazonas, 240 - Centro";
            payment = "Pix";
            showOffer();
        });
        LinearLayout.LayoutParams goodLp = matchWrapTop();
        controls.addView(good, goodLp);

        batteryToggle = new CheckBox(this);
        batteryToggle.setText("Bateria automática (oferta ↔ aceite a cada 12s)");
        batteryToggle.setTextColor(Color.rgb(180, 190, 215));
        batteryToggle.setTextSize(13);
        batteryToggle.setButtonTintList(android.content.res.ColorStateList.valueOf(
                Color.rgb(245, 184, 0)));
        batteryToggle.setOnCheckedChangeListener((buttonView, checked) -> {
            batteryRunning = checked;
            handler.removeCallbacks(batteryTick);
            if (checked) handler.postDelayed(batteryTick, 12000L);
        });
        LinearLayout.LayoutParams toggleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        toggleLp.topMargin = dp(10);
        controls.addView(batteryToggle, toggleLp);

        TextView footer = new TextView(this);
        footer.setText("Use para cadastrar o package no painel e validar print da oferta + pós-aceite.");
        footer.setTextColor(Color.rgb(139, 147, 176));
        footer.setTextSize(11);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerLp.topMargin = dp(18);
        root.addView(footer, footerLp);

        return scroll;
    }

    private void randomizeOffer() {
        brand = BRANDS[random.nextInt(BRANDS.length)];
        fare = 8.0 + random.nextInt(2800) / 100.0;
        pickupKm = 0.3 + random.nextInt(470) / 100.0;
        tripKm = 2.0 + random.nextInt(1800) / 100.0;
        minutes = 5 + random.nextInt(41);
        origin = ORIGINS[random.nextInt(ORIGINS.length)];
        destination = DESTINATIONS[random.nextInt(DESTINATIONS.length)];
        payment = PAYMENTS[random.nextInt(PAYMENTS.length)];
        passengerName = PASSENGERS[random.nextInt(PASSENGERS.length)];
        accepted = false;
    }

    private void showOffer() {
        accepted = false;
        statusView.setText("Oferta de corrida • " + payment);
        brandView.setText(brand);
        fareView.setText(String.format(Locale.forLanguageTag("pt-BR"), "R$ %.2f", fare));
        metaView.setText(String.format(Locale.forLanguageTag("pt-BR"),
                "4,%d · Passageiro", 5 + random.nextInt(5)));
        pickupView.setText(String.format(Locale.forLanguageTag("pt-BR"),
                "%d min (%.1f km) %s", Math.max(1, Math.round(pickupKm * 4)), pickupKm, origin));
        tripView.setText(String.format(Locale.forLanguageTag("pt-BR"),
                "%d min (%.1f km) %s", minutes, tripKm, destination));
        offerActions.setVisibility(View.VISIBLE);
        acceptedActions.setVisibility(View.GONE);
        passengerView.setVisibility(View.GONE);
        chatActions.setVisibility(View.GONE);
    }

    private void showAccepted() {
        accepted = true;
        statusView.setText("Corrida aceita");
        brandView.setText(brand);
        fareView.setText(String.format(Locale.forLanguageTag("pt-BR"), "R$ %.2f", fare));
        metaView.setText("A caminho do passageiro");
        pickupView.setText(String.format(Locale.forLanguageTag("pt-BR"),
                "%d min (%.1f km) até o passageiro • %s", Math.max(1, Math.round(pickupKm * 4)), pickupKm, origin));
        tripView.setText(String.format(Locale.forLanguageTag("pt-BR"),
                "Destino: %s", destination));
        passengerView.setText("Passageiro: " + passengerName);
        passengerView.setVisibility(View.VISIBLE);
        offerActions.setVisibility(View.GONE);
        acceptedActions.setVisibility(View.VISIBLE);
        chatActions.setVisibility(View.GONE);
    }

    private Button actionButton(String text, int bg, int fg) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTextColor(fg);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable bgDrawable = new GradientDrawable();
        bgDrawable.setColor(bg);
        bgDrawable.setCornerRadius(dp(12));
        button.setBackground(bgDrawable);
        button.setPadding(dp(10), dp(12), dp(10), dp(12));
        return button;
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private LinearLayout.LayoutParams weightedWithStart() {
        LinearLayout.LayoutParams lp = weighted();
        lp.setMarginStart(dp(10));
        return lp;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams matchWrapTop() {
        LinearLayout.LayoutParams lp = matchWrap();
        lp.topMargin = dp(8);
        return lp;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
