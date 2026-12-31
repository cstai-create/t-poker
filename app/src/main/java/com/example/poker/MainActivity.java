package com.example.poker;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.NumberPicker;
import android.widget.SeekBar;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        NumberPicker npPlayers = findViewById(R.id.npPlayers);
        npPlayers.setMinValue(2);
        npPlayers.setMaxValue(10);
        npPlayers.setValue(5);
        npPlayers.setWrapSelectorWheel(false);

        SeekBar sbChips = findViewById(R.id.sbChips);
        TextView tvChipsVal = findViewById(R.id.tvChipsVal);
        sbChips.setMax(99);
        sbChips.setProgress(9);
        tvChipsVal.setText("初始筹码: 1000");
        sbChips.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                tvChipsVal.setText("初始筹码: " + (100 + progress * 100));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        Button btnStart = findViewById(R.id.btnStart);
        btnStart.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, GameActivity.class);
            intent.putExtra("players", npPlayers.getValue());
            intent.putExtra("chips", 100 + sbChips.getProgress() * 100);
            startActivity(intent);
        });
    }
}
