package com.bouncerz.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** A plain notepad: a list of notes, no account and no sync. */
public class NotesActivity extends EpicActivity {

    private Prefs prefs;
    private Palette pal;
    private NotesRepo repo;
    private LinearLayout list;

    private static final int REQUEST_EXPORT_NOTES = 2201;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        pal = Palette.of(prefs.accentColor(), prefs.light());
        getWindow().setBackgroundDrawable(new ColorDrawable(pal.bgTop));
        repo = new NotesRepo(this);
        repo.load();
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        repo.load();
        rebuildList();
    }

    private void buildUi() {
        Window window = getWindow();
        window.setStatusBarColor(pal.bgTop);
        window.setNavigationBarColor(pal.bgTop);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{pal.bgTop, pal.bgBottom}));
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16), 0);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(R.string.notepad_title);
        title.setTextSize(23f);
        title.setTextColor(pal.text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        header.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView create = new TextView(this);
        create.setText(R.string.action_new_note);
        create.setTextSize(13.5f);
        create.setGravity(Gravity.CENTER);
        create.setPadding(Ui.dp(this, 16), Ui.dp(this, 11), Ui.dp(this, 16), Ui.dp(this, 11));
        create.setTextColor(pal.onAccent);
        create.setBackground(Ui.ripple(pal.accent, Ui.dp(this, 18), pal.ripple));
        create.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openEditor(null);
            }
        });
        header.addView(create);

        TextView export = new TextView(this);
        export.setText(R.string.action_export_notes);
        export.setTextSize(13.5f);
        export.setGravity(Gravity.CENTER);
        export.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11));
        export.setTextColor(pal.textDim);
        export.setBackground(Ui.ripple(pal.card, Ui.dp(this, 18), pal.ripple));
        export.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportNotes();
            }
        });
        LinearLayout.LayoutParams exportParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        exportParams.rightMargin = Ui.dp(this, 8);
        header.addView(export, exportParams);

        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 28));
        scroll.addView(list, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private void rebuildList() {
        if (list == null) {
            return;
        }
        list.removeAllViews();
        if (repo.all().isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.note_empty);
            empty.setTextSize(14f);
            empty.setTextColor(pal.textFaint);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(Ui.dp(this, 20), Ui.dp(this, 64), Ui.dp(this, 20), 0);
            list.addView(empty);
            return;
        }
        for (NotesRepo.Note note : repo.all()) {
            list.addView(buildRow(note));
        }
    }

    private View buildRow(final NotesRepo.Note note) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        card.setBackground(Ui.ripple(pal.card, Ui.dp(this, 18), pal.ripple));

        TextView title = new TextView(this);
        String heading = note.displayTitle();
        title.setText(heading.isEmpty() ? getString(R.string.note_untitled) : heading);
        title.setTextSize(16.5f);
        title.setTextColor(pal.text);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(title);

        String snippet = note.snippet();
        TextView body = new TextView(this);
        body.setText(snippet.isEmpty() ? getString(R.string.note_no_body) : snippet);
        body.setTextSize(13f);
        body.setTextColor(pal.textDim);
        body.setMaxLines(2);
        body.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyParams.topMargin = Ui.dp(this, 4);
        card.addView(body, bodyParams);

        TextView when = new TextView(this);
        when.setText(DateUtils.getRelativeTimeSpanString(note.updated).toString());
        when.setTextSize(11f);
        when.setTextColor(pal.textFaint);
        LinearLayout.LayoutParams whenParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        whenParams.topMargin = Ui.dp(this, 8);
        card.addView(when, whenParams);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        card.setLayoutParams(params);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openEditor(note.id);
            }
        });
        card.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                confirmDelete(note);
                return true;
            }
        });
        return card;
    }

    /**
     * Writes every note into a text file the user picks, through the system's own save
     * dialog: no storage permission, and the file lands wherever they choose.
     */
    private void exportNotes() {
        repo.load();
        if (repo.all().isEmpty()) {
            Toast.makeText(this, R.string.export_notes_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        String name = getString(R.string.export_notes_filename) + "-"
                + new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date()) + ".txt";
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TITLE, name);
            startActivityForResult(intent, REQUEST_EXPORT_NOTES);
        } catch (Throwable t) {
            // No save dialog on this phone: hand the text to the share sheet instead.
            shareNotes();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_EXPORT_NOTES) {
            return;
        }
        Uri target = data == null ? null : data.getData();
        if (resultCode != RESULT_OK || target == null) {
            return;
        }
        OutputStream out = null;
        try {
            out = getContentResolver().openOutputStream(target);
            if (out == null) {
                throw new IllegalStateException("no stream for " + target);
            }
            out.write(exportText().getBytes("UTF-8"));
            out.flush();
            Toast.makeText(this, R.string.notes_exported, Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, R.string.notes_export_failed, Toast.LENGTH_SHORT).show();
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Throwable ignored) {
                    // best effort
                }
            }
        }
    }

    private void shareNotes() {
        try {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.notepad_title));
            share.putExtra(Intent.EXTRA_TEXT, exportText());
            startActivity(Intent.createChooser(share, getString(R.string.action_export_notes)));
        } catch (Throwable t) {
            Toast.makeText(this, R.string.notes_export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    /** Plain text, newest note first, each with the date it was last edited. */
    private String exportText() {
        repo.load();
        SimpleDateFormat when = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault());
        StringBuilder text = new StringBuilder();
        text.append(getString(R.string.notepad_title)).append('\n');
        text.append(when.format(new Date())).append("\n\n");
        for (NotesRepo.Note note : repo.all()) {
            String heading = note.displayTitle();
            text.append("--------------------------------------------------\n");
            text.append(heading.isEmpty() ? getString(R.string.note_untitled) : heading).append('\n');
            text.append(when.format(new Date(note.updated))).append("\n\n");
            text.append(note.body == null ? "" : note.body.trim()).append("\n\n");
        }
        return text.toString();
    }

    private void openEditor(String noteId) {
        Intent intent = new Intent(this, NoteEditorActivity.class);
        if (noteId != null) {
            intent.putExtra(NoteEditorActivity.EXTRA_NOTE_ID, noteId);
        }
        startActivity(intent);
    }

    private void confirmDelete(final NotesRepo.Note note) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.note_delete_title);
        builder.setPositiveButton(R.string.action_delete, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                repo.delete(note.id);
                rebuildList();
                Toast.makeText(NotesActivity.this, R.string.note_deleted, Toast.LENGTH_SHORT).show();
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
}
