
package com.mangareader.translator;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int PICK_IMAGE = 100;
    private ImageView pageView;
    private TextView pageInfo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16, 16, 16, 16);
        root.setBackgroundColor(Color.rgb(23, 20, 33));

        TextView title = new TextView(this);
        title.setText("Manga Reader Translator");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 12, 0, 20);
        root.addView(title);

        pageView = new ImageView(this);
        pageView.setBackgroundColor(Color.rgb(40, 36, 52));
        pageView.setScaleType(ImageView.ScaleType.FIT_CENTER);

        LinearLayout.LayoutParams imageParams =
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1
            );
        root.addView(pageView, imageParams);

        pageInfo = new TextView(this);
        pageInfo.setText("اختر صور صفحات المانهوا للبدء");
        pageInfo.setTextColor(Color.WHITE);
        pageInfo.setGravity(Gravity.CENTER);
        pageInfo.setPadding(0, 12, 0, 12);
        root.addView(pageInfo);

        Button chooseButton = new Button(this);
        chooseButton.setText("اختيار صورة الفصل");
        root.addView(chooseButton);

        Button translateButton = new Button(this);
        translateButton.setText("ترجمة الصفحة");
        root.addView(translateButton);

        chooseButton.setOnClickListener(v -> chooseImage());

        translateButton.setOnClickListener(v ->
            Toast.makeText(
                this,
                "محرك الترجمة قيد التطوير",
                Toast.LENGTH_SHORT
            ).show()
        );

        setContentView(root);
    }

    private void chooseImage() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(
        int requestCode,
        int resultCode,
        Intent data
    ) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_IMAGE &&
            resultCode == RESULT_OK &&
            data != null) {

            Uri imageUri = data.getData();

            if (imageUri != null) {
                pageView.setImageURI(imageUri);
                pageInfo.setText("تم تحميل صفحة المانهوا");
            }
        }
    }
}
