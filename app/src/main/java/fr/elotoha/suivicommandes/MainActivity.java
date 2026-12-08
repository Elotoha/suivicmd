package fr.elotoha.suivicommandes;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.database.sqlite.SQLiteException;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public final class MainActivity extends Activity {
    private static final int PAPER = 0xfff4f5ee;
    private static final int SURFACE = 0xfffdfdf9;
    private static final int INK = 0xff182821;
    private static final int MUTED = 0xff53625a;
    private static final int LINE = 0xffdce2d7;
    private static final int TEAL = 0xff175143;
    private static final int GREEN_INK = 0xff285640;
    private static final int GREEN_WASH = 0xffe0edda;
    private static final int RED = 0xff8e302a;
    private static final int RED_WASH = 0xfffae6e2;
    private static final int AMBER = 0xff6a4a12;
    private static final int AMBER_WASH = 0xfff5ecd0;
    private static final int MATCH = LinearLayout.LayoutParams.MATCH_PARENT;
    private static final int WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface DISPLAY = Typeface.create("sans-serif", Typeface.BOLD);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("d/M", Locale.FRANCE);
    private static final DateTimeFormatter FULL_DATE = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.FRANCE);
    private static final DateTimeFormatter BUILD_DATE =
            DateTimeFormatter.ofPattern("d MMMM uuuu 'à' HH:mm", Locale.FRANCE);

    private enum Page { LIST, DETAIL, EDITOR }

    private OrderStore store;
    private Page page = Page.LIST;
    private long orderId;
    private LocalDate displayedDay;
    private Editor editor;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable clock = new Runnable() {
        @Override public void run() {
            if (page != Page.EDITOR && !LocalDate.now().equals(displayedDay)) {
                if (page == Page.DETAIL) showDetail(orderId);
                else showList();
            }
            handler.postDelayed(this, 60_000);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        store = new OrderStore(this);
        if (state == null) {
            showList();
            return;
        }

        long id = state.getLong("order_id");
        Page savedPage = Page.valueOf(state.getString("page", Page.LIST.name()));
        switch (savedPage) {
            case DETAIL -> showDetail(id);
            case EDITOR -> showEditor(id, state.getBundle("draft"));
            case LIST -> showList();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        clock.run();
    }

    @Override protected void onPause() {
        handler.removeCallbacks(clock);
        super.onPause();
    }

    @Override protected void onDestroy() {
        store.close();
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("page", page.name());
        out.putLong("order_id", orderId);
        if (page == Page.EDITOR) out.putBundle("draft", editor.saveDraft());
    }

    @Override public void onBackPressed() {
        switch (page) {
            case LIST -> super.onBackPressed();
            case DETAIL -> showList();
            case EDITOR -> {
                hideKeyboard();
                if (orderId == 0) showList();
                else showDetail(orderId);
            }
        }
    }

    private void showList() {
        page = Page.LIST;
        orderId = 0;
        editor = null;
        displayedDay = LocalDate.now();
        LinearLayout root = screen(R.string.orders);
        LinearLayout content = scrollContent(root, true);
        try {
            List<Order> orders = store.findAll();
            if (orders.isEmpty()) {
                showEmpty(content);
            } else {
                for (Order order : orders) add(content, orderCard(order), 0, 10);
            }
        } catch (SQLiteException error) {
            add(content, text(getString(R.string.load_error), 16, INK, MEDIUM), 20, 0);
            add(content, button(R.string.try_again, SURFACE, TEAL, v -> showList()), 12, 0);
        }

        LinearLayout footer = column();
        footer.setPadding(dp(20), dp(6), dp(20), dp(14));
        add(footer, button(R.string.add_order, TEAL, Color.WHITE, v -> showEditor(0, null)), 0, 0);
        add(root, footer, 0, 0);
    }

    private void showEmpty(LinearLayout content) {
        content.setGravity(Gravity.CENTER);
        ImageView emblem = new ImageView(this);
        emblem.setImageResource(R.drawable.ic_app);
        emblem.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        content.addView(emblem, new LinearLayout.LayoutParams(dp(82), dp(82)));

        TextView title = text(getString(R.string.empty_title), 24, INK, DISPLAY);
        title.setGravity(Gravity.CENTER);
        add(content, title, 18, 0);

        TextView message = text(getString(R.string.empty_message), 15, MUTED, Typeface.DEFAULT);
        message.setGravity(Gravity.CENTER);
        add(content, message, 6, 18);
    }

    private View orderCard(Order order) {
        LinearLayout card = column();
        card.setBackground(ripple(SURFACE, LINE, 18));
        card.setPadding(dp(16), dp(13), dp(16), dp(13));
        card.setFocusable(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) card.setScreenReaderFocusable(true);
        card.setOnClickListener(v -> showDetail(order.id));

        TextView description = listLine(order.description, 19, INK, DISPLAY);
        markHeading(description);
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(description, new LinearLayout.LayoutParams(0, WRAP, 1));
        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.ic_next);
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        heading.addView(chevron, new LinearLayout.LayoutParams(dp(20), dp(20)));
        add(card, heading, 0, 0);
        add(card, listLine(order.merchant, 14, TEAL, MEDIUM), 3, 0);
        add(card, listLine(getString(R.string.list_ordered, SHORT_DATE.format(order.orderedOn)),
                14, MUTED, Typeface.DEFAULT), 6, 0);
        add(card, listLine(getString(R.string.list_expected, SHORT_DATE.format(order.expectedOn)),
                14, INK, MEDIUM), 2, 0);
        add(card, listLine(getString(R.string.list_place, order.place), 14, MUTED, Typeface.DEFAULT), 2, 0);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        statusParams.topMargin = dp(8);
        card.addView(statusBadge(order.statusOn(displayedDay)), statusParams);
        return card;
    }

    private void showDetail(long id) {
        Order order = findOrder(id);
        if (order == null) {
            showList();
            return;
        }
        page = Page.DETAIL;
        orderId = id;
        editor = null;
        displayedDay = LocalDate.now();
        LinearLayout content = scrollContent(screen(R.string.order_details), false);

        LinearLayout details = column();
        details.setBackground(shape(SURFACE, LINE, 20));
        details.setPadding(dp(19), dp(18), dp(19), dp(18));
        add(content, details, 0, 18);
        details.addView(statusBadge(order.statusOn(displayedDay)), new LinearLayout.LayoutParams(WRAP, WRAP));

        TextView description = text(order.description, 25, INK, DISPLAY);
        markHeading(description);
        add(details, description, 12, 4);
        detailLine(details, R.string.merchant, order.merchant);
        detailLine(details, R.string.ordered_on, FULL_DATE.format(order.orderedOn));
        detailLine(details, R.string.expected_on, FULL_DATE.format(order.expectedOn));
        detailLine(details, R.string.delivery_place, order.place);
        if (order.receivedOn != null) {
            detailLine(details, R.string.received_on, FULL_DATE.format(order.receivedOn));
        }

        boolean received = order.receivedOn != null;
        add(content, button(received ? R.string.undo_received : R.string.mark_received,
                TEAL, Color.WHITE, v -> setReceived(order)), 0, 8);
        add(content, button(R.string.edit, SURFACE, TEAL, v -> showEditor(order.id, null)), 0, 8);
        add(content, button(R.string.delete_order, PAPER, RED, v -> confirmDelete(order.id)), 0, 0);
    }

    private void detailLine(LinearLayout card, int label, String value) {
        View divider = new View(this);
        divider.setBackgroundColor(LINE);
        LinearLayout.LayoutParams separator = new LinearLayout.LayoutParams(MATCH, dp(1));
        separator.setMargins(0, dp(12), 0, dp(10));
        card.addView(divider, separator);
        add(card, text(getString(label), 13, MUTED, MEDIUM), 0, 2);
        add(card, text(value, 16, INK, Typeface.DEFAULT), 0, 0);
    }

    private TextView statusBadge(Order.Status status) {
        int label;
        int color;
        int fill;
        switch (status) {
            case RECEIVED -> {
                label = R.string.status_received;
                color = GREEN_INK;
                fill = GREEN_WASH;
            }
            case LATE -> {
                label = R.string.status_late;
                color = RED;
                fill = RED_WASH;
            }
            case DUE_TODAY -> {
                label = R.string.status_today;
                color = AMBER;
                fill = AMBER_WASH;
            }
            default -> {
                label = R.string.status_on_time;
                color = TEAL;
                fill = 0xffe6eee8;
            }
        }
        TextView badge = text(getString(label), 13, color, MEDIUM);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        badge.setBackground(shape(fill, Color.TRANSPARENT, 20));
        return badge;
    }

    private void setReceived(Order order) {
        try {
            store.setReceived(order.id, order.receivedOn == null ? LocalDate.now() : null);
            showDetail(order.id);
        } catch (SQLiteException error) {
            notifyUser(R.string.storage_error);
        }
    }

    private void confirmDelete(long id) {
        AlertDialog confirm = new AlertDialog.Builder(this)
                .setTitle(R.string.delete_order)
                .setMessage(R.string.delete_prompt)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    try {
                        store.delete(id);
                        showList();
                        notifyUser(R.string.order_deleted);
                    } catch (SQLiteException error) {
                        notifyUser(R.string.storage_error);
                    }
                })
                .show();
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(RED);
    }

    private Order findOrder(long id) {
        try {
            return store.find(id);
        } catch (SQLiteException error) {
            notifyUser(R.string.load_error);
            return null;
        }
    }

    private void showEditor(long id, Bundle draft) {
        Order order = id == 0 ? null : findOrder(id);
        if (id != 0 && order == null) {
            showList();
            return;
        }
        page = Page.EDITOR;
        orderId = id;
        LinearLayout content = scrollContent(screen(id == 0 ? R.string.new_order : R.string.edit_order), false);
        editor = new Editor(content, order, draft);
        add(content, button(R.string.save, TEAL, Color.WHITE, v -> editor.persist()), 18, 0);
    }

    private void showAbout() {
        String date = BUILD_DATE.format(Instant.parse(BuildConfig.BUILD_INSTANT).atZone(ZoneId.systemDefault()));
        new AlertDialog.Builder(this)
                .setTitle(R.string.app_name)
                .setMessage(getString(R.string.about_version, BuildConfig.VERSION_NAME, date))
                .setPositiveButton(R.string.close, null)
                .show();
    }

    private LinearLayout screen(int titleId) {
        FrameLayout surface = new FrameLayout(this);
        surface.setBackgroundColor(PAPER);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
            surface.setOnApplyWindowInsetsListener((view, insets) -> {
                WindowInsetsController controls = view.getWindowInsetsController();
                if (controls != null) {
                    int appearance = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    controls.setSystemBarsAppearance(appearance, appearance);
                }
                var bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                var ime = insets.getInsets(WindowInsets.Type.ime());
                view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
                return insets;
            });
        }

        LinearLayout root = column();
        root.setFocusableInTouchMode(true);
        int width = getResources().getConfiguration().screenWidthDp > 620 ? dp(620) : MATCH;
        surface.addView(root, new FrameLayout.LayoutParams(width, MATCH, Gravity.CENTER_HORIZONTAL));
        setContentView(surface);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(page == Page.LIST ? 20 : 10), dp(8), dp(12), dp(12));
        if (page != Page.LIST) {
            header.addView(iconButton(R.drawable.ic_back, R.string.back, v -> onBackPressed()),
                    new LinearLayout.LayoutParams(dp(48), dp(48)));
        }

        TextView title = text(getString(titleId), page == Page.LIST ? 32 : 23, INK, DISPLAY);
        markHeading(title);
        header.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1));
        if (page == Page.LIST) {
            header.addView(iconButton(R.drawable.ic_info, R.string.about, v -> showAbout()),
                    new LinearLayout.LayoutParams(dp(48), dp(48)));
        }
        add(root, header, 0, 0);
        return root;
    }

    private LinearLayout scrollContent(LinearLayout root, boolean fillViewport) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(fillViewport);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));
        LinearLayout content = column();
        content.setPadding(dp(20), dp(3), dp(20), dp(16));
        scroll.addView(content, new FrameLayout.LayoutParams(MATCH, WRAP));
        return content;
    }

    private ImageButton iconButton(int icon, int label, View.OnClickListener action) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(icon);
        button.setColorFilter(TEAL);
        button.setContentDescription(getString(label));
        button.setBackground(ripple(Color.TRANSPARENT, Color.TRANSPARENT, 28));
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setOnClickListener(action);
        return button;
    }

    private Button button(int label, int fill, int color, View.OnClickListener action) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(label);
        button.setTypeface(MEDIUM);
        button.setTextSize(15);
        button.setTextColor(color);
        button.setMinHeight(dp(52));
        button.setPadding(dp(13), dp(8), dp(13), dp(8));
        button.setStateListAnimator(null);
        button.setBackground(ripple(fill, fill == SURFACE ? LINE : Color.TRANSPARENT, 14));
        button.setOnClickListener(action);
        return button;
    }

    private TextView listLine(String value, int size, int color, Typeface typeface) {
        TextView line = text(value, size, color, typeface);
        line.setSingleLine(true);
        line.setEllipsize(TextUtils.TruncateAt.END);
        return line;
    }

    private TextView text(String value, int size, int color, Typeface typeface) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setTypeface(typeface);
        return text;
    }

    private void markHeading(View view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) view.setAccessibilityHeading(true);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private void add(LinearLayout parent, View child, int top, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH, WRAP);
        params.setMargins(0, dp(top), 0, dp(bottom));
        parent.addView(child, params);
    }

    private GradientDrawable shape(int color, int stroke, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        if (stroke != Color.TRANSPARENT) shape.setStroke(dp(1), stroke);
        return shape;
    }

    private RippleDrawable ripple(int fill, int stroke, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x2613664c),
                shape(fill, stroke, radius), shape(Color.WHITE, Color.TRANSPARENT, radius));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(), 0);
            focus.clearFocus();
        }
    }

    private void notifyUser(int message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private final class Editor {
        private static final String AMAZON = "Amazon";
        private static final String FNAC = "Fnac";

        private final EditText description;
        private final EditText place;
        private final RadioGroup merchants;
        private final RadioButton amazon;
        private final RadioButton fnac;
        private final Button orderedButton;
        private final Button expectedButton;
        private final TextView error;
        private LocalDate orderedOn;
        private LocalDate expectedOn;

        Editor(LinearLayout content, Order order, Bundle draft) {
            orderedOn = order == null ? LocalDate.now() : order.orderedOn;
            expectedOn = order == null ? null : order.expectedOn;
            String merchant = order == null ? "" : order.merchant;
            String descriptionText = order == null ? "" : order.description;
            String placeText = order == null ? "" : order.place;
            if (draft != null) {
                orderedOn = LocalDate.ofEpochDay(draft.getLong("ordered_on"));
                expectedOn = draft.containsKey("expected_on")
                        ? LocalDate.ofEpochDay(draft.getLong("expected_on")) : null;
                merchant = draft.getString("merchant", "");
                descriptionText = draft.getString("description", "");
                placeText = draft.getString("place", "");
            }

            merchants = new RadioGroup(MainActivity.this);
            merchants.setId(View.generateViewId());
            merchants.setOrientation(RadioGroup.HORIZONTAL);
            merchants.setBackground(shape(SURFACE, LINE, 14));
            merchants.setPadding(dp(9), 0, dp(9), 0);
            amazon = addMerchant(AMAZON);
            fnac = addMerchant(FNAC);
            if (AMAZON.equals(merchant)) merchants.check(amazon.getId());
            else if (FNAC.equals(merchant)) merchants.check(fnac.getId());
            label(content, R.string.merchant, merchants.getId(), 0);
            add(content, merchants, 4, 0);

            description = field(R.string.description_hint, descriptionText, 560);
            label(content, R.string.description, description.getId(), 14);
            add(content, description, 4, 0);

            orderedButton = dateButton(content, R.string.ordered_on, orderedOn, date -> {
                orderedOn = date;
                updateDates();
            });
            expectedButton = dateButton(content, R.string.expected_on, expectedOn, date -> {
                expectedOn = date;
                updateDates();
            });

            place = field(R.string.delivery_place_hint, placeText, 280);
            label(content, R.string.delivery_place, place.getId(), 14);
            add(content, place, 4, 0);

            error = text("", 14, RED, MEDIUM);
            error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            error.setVisibility(View.GONE);
            add(content, error, 9, 0);
        }

        private RadioButton addMerchant(String name) {
            RadioButton radio = new RadioButton(MainActivity.this);
            radio.setId(View.generateViewId());
            radio.setText(name);
            radio.setTextColor(INK);
            radio.setTypeface(MEDIUM);
            radio.setMinHeight(dp(49));
            merchants.addView(radio, new RadioGroup.LayoutParams(0, WRAP, 1));
            return radio;
        }

        private String selectedMerchant() {
            int id = merchants.getCheckedRadioButtonId();
            if (id == amazon.getId()) return AMAZON;
            if (id == fnac.getId()) return FNAC;
            return "";
        }

        private EditText field(int hint, String value, int limit) {
            EditText field = new EditText(MainActivity.this);
            field.setId(View.generateViewId());
            field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            field.setMaxLines(5);
            field.setTextSize(16);
            field.setTextColor(INK);
            field.setHintTextColor(MUTED);
            field.setFilters(new InputFilter[] {new InputFilter.LengthFilter(limit)});
            field.setHint(hint);
            field.setText(value);
            field.setMinHeight(dp(52));
            field.setPadding(dp(12), dp(10), dp(12), dp(10));
            field.setBackground(shape(SURFACE, LINE, 14));
            return field;
        }

        private void label(LinearLayout content, int label, int fieldId, int top) {
            TextView labelView = text(getString(label), 14, MUTED, MEDIUM);
            if (fieldId != View.NO_ID) labelView.setLabelFor(fieldId);
            add(content, labelView, top, 0);
        }

        private Button dateButton(LinearLayout content, int label, LocalDate date, Consumer<LocalDate> onSelect) {
            Button button = button(R.string.choose_date, SURFACE, TEAL, v -> {
                hideKeyboard();
                LocalDate initial = label == R.string.ordered_on ? orderedOn : expectedOn;
                if (initial == null) initial = orderedOn;
                DatePickerDialog picker = new DatePickerDialog(MainActivity.this,
                        (view, year, month, day) -> onSelect.accept(LocalDate.of(year, month + 1, day)),
                        initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
                picker.setButton(AlertDialog.BUTTON_POSITIVE, getString(R.string.choose), picker);
                picker.setButton(AlertDialog.BUTTON_NEGATIVE, getString(R.string.cancel),
                        (dialog, which) -> dialog.cancel());
                picker.show();
            });
            button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            setDateText(button, label, date);
            label(content, label, View.NO_ID, 14);
            add(content, button, 4, 0);
            return button;
        }

        private void setDateText(Button button, int label, LocalDate date) {
            String value = date == null ? getString(R.string.choose_date) : FULL_DATE.format(date);
            button.setText(value);
            button.setContentDescription(getString(R.string.date_action, getString(label), value));
        }

        private void updateDates() {
            setDateText(orderedButton, R.string.ordered_on, orderedOn);
            setDateText(expectedButton, R.string.expected_on, expectedOn);
            error.setVisibility(View.GONE);
        }

        Bundle saveDraft() {
            Bundle draft = new Bundle();
            draft.putString("merchant", selectedMerchant());
            draft.putString("description", description.getText().toString());
            draft.putString("place", place.getText().toString());
            draft.putLong("ordered_on", orderedOn.toEpochDay());
            if (expectedOn != null) draft.putLong("expected_on", expectedOn.toEpochDay());
            return draft;
        }

        void persist() {
            error.setVisibility(View.GONE);
            String merchant = selectedMerchant();
            String descriptionText = description.getText().toString().trim();
            String placeText = place.getText().toString().trim();
            if (merchant.isEmpty()) {
                showError(R.string.merchant_required);
                return;
            }
            if (descriptionText.isEmpty()) {
                description.setError(getString(R.string.description_required));
                description.requestFocus();
                return;
            }
            if (expectedOn == null) {
                showError(R.string.date_required);
                return;
            }
            if (expectedOn.isBefore(orderedOn)) {
                showError(R.string.invalid_delivery_date);
                return;
            }
            if (placeText.isEmpty()) {
                place.setError(getString(R.string.delivery_place_required));
                place.requestFocus();
                return;
            }

            try {
                long id = store.save(orderId, merchant, descriptionText, placeText, orderedOn, expectedOn);
                hideKeyboard();
                showDetail(id);
                notifyUser(R.string.order_saved);
            } catch (SQLiteException storageError) {
                showError(R.string.storage_error);
            }
        }

        private void showError(int message) {
            error.setText(message);
            error.setVisibility(View.VISIBLE);
        }
    }
}
