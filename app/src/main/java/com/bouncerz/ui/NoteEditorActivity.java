package com.bouncerz.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Edits one note: a title and a message. Leaving the screen saves what you typed. */
public class NoteEditorActivity extends EpicActivity {

    public static final String EXTRA_NOTE_ID = "noteId";

    private Prefs prefs;
    private Palette pal;
    private NotesRepo repo;
    private String noteId;
    private EditText titleField;
    private EditText bodyField;
    private boolean deleted;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        pal = Palette.of(prefs.accentColor(), prefs.light());
        getWindow().setBackgroundDrawable(new ColorDrawable(pal.bgTop));
        repo = new NotesRepo(this);
        repo.load();

        noteId = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_NOTE_ID);
        NotesRepo.Note note = noteId == null ? null : repo.find(noteId);
        if (note == null) {
            noteId = null;
        }
        buildUi(note);
    }

    private void buildUi(NotesRepo.Note note) {
        Window window = getWindow();
        window.setStatusBarColor(pal.bgTop);
        window.setNavigationBarColor(pal.bgTop);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{pal.bgTop, pal.bgBottom}));
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 16));

        TextView heading = new TextView(this);
        heading.setText(note == null ? R.string.note_new : R.string.notepad_title);
        heading.setTextSize(23f);
        heading.setTextColor(pal.text);
        heading.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                android.graphics.Typeface.NORMAL));
        root.addView(heading);

        titleField = new EditText(this);
        titleField.setHint(R.string.note_title_hint);
        titleField.setText(note == null ? "" : note.title);
        titleField.setTextSize(16f);
        titleField.setSingleLine(true);
        titleField.setTextColor(pal.text);
        titleField.setHintTextColor(pal.textFaint);
        titleField.setBackground(Ui.roundStroke(pal.card, Ui.dp(this, 16), Ui.dp(this, 1), pal.stroke));
        titleField.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = Ui.dp(this, 16);
        root.addView(titleField, titleParams);

        bodyField = new EditText(this);
        bodyField.setHint(R.string.note_body_hint);
        bodyField.setText(note == null ? "" : note.body);
        bodyField.setTextSize(15f);
        bodyField.setGravity(Gravity.TOP | Gravity.START);
        bodyField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        bodyField.setTextColor(pal.text);
        bodyField.setHintTextColor(pal.textFaint);
        bodyField.setBackground(Ui.roundStroke(pal.card, Ui.dp(this, 16), Ui.dp(this, 1), pal.stroke));
        bodyField.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        bodyParams.topMargin = Ui.dp(this, 10);
        root.addView(bodyField, bodyParams);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        barParams.topMargin = Ui.dp(this, 12);
        root.addView(bar, barParams);

        if (noteId != null) {
            TextView delete = actionButton(getString(R.string.action_delete), false);
            delete.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    confirmDelete();
                }
            });
            bar.addView(delete);
        }

        View spacer = new View(this);
        bar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView save = actionButton(getString(R.string.action_save), true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                persist(true);
                finish();
            }
        });
        bar.addView(save);

        setContentView(root);
    }

    private TextView actionButton(String text, boolean accent) {
        TextView button = new TextView(this);
        button.setText(text);
        button.setTextSize(14f);
        button.setGravity(Gravity.CENTER);
        button.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
        button.setTextColor(accent ? pal.onAccent : pal.text);
        button.setBackground(Ui.ripple(accent ? pal.accent : pal.card, Ui.dp(this, 16), pal.ripple));
        return button;
    }

    /** Writes the note; an empty note is only removed when the user is done with it. */
    private void persist(boolean done) {
        if (deleted || titleField == null || bodyField == null) {
            return;
        }
        String title = titleField.getText().toString().trim();
        String body = bodyField.getText().toString().trim();
        if (title.isEmpty() && body.isEmpty()) {
            if (done && noteId != null) {
                repo.delete(noteId);
                deleted = true;
                Toast.makeText(this, R.string.note_deleted, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        NotesRepo.Note note = noteId == null ? null : repo.find(noteId);
        if (note == null) {
            note = repo.create();
            noteId = note.id;
        }
        if (title.equals(note.title) && body.equals(note.body)) {
            return;
        }
        note.title = title;
        note.body = body;
        repo.upsert(note);
        if (done) {
            Toast.makeText(this, R.string.note_saved, Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmDelete() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.note_delete_title);
        builder.setPositiveButton(R.string.action_delete, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                if (noteId != null) {
                    repo.delete(noteId);
                }
                deleted = true;
                Toast.makeText(NoteEditorActivity.this, R.string.note_deleted,
                        Toast.LENGTH_SHORT).show();
                finish();
            }
        });
        builder.setNegativeButton(R.string.action_cancel, null);
        AlertDialog dialog = builder.create();
        dialog.show();
        try {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(pal.accent);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(pal.textDim);
        } catch (Throwable ignored) {
            // default button colours are fine
        }
    }

    @Override
    public void onBackPressed() {
        persist(true);
        finish();
    }

    @Override
    protected void onPause() {
        super.onPause();
        persist(false);
    }
}
