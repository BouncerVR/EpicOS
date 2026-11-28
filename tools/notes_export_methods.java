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

