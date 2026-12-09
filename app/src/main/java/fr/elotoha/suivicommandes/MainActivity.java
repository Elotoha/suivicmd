package fr.elotoha.suivicommandes;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.SharedPreferences;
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
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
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
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public final class MainActivity extends Activity {
    private static final int PAPER = 0xfff4f5ee;
    private static final int SURFACE = 0xfffdfdf9;
    private static final int INK = 0xff182821;
    private static final int MUTED = 0xff53625a;
    private static final int LINE = 0xffdce2d7;
    private static final int TEAL = 0xff175143;
    private static final int GREEN_INK = 0xff285640;
    private static final int GREEN_WASH = 0xffe0edda;
    private static final int RECEIVED_SURFACE = 0xffeaf3e7;
    private static final int RECEIVED_BORDER = 0xffb5cbb0;
    private static final int RED = 0xff8e302a;
    private static final int RED_WASH = 0xfffae6e2;
    private static final int AMBER = 0xff6a4a12;
    private static final int AMBER_WASH = 0xfff5ecd0;
    private static final int MATCH = LinearLayout.LayoutParams.MATCH_PARENT;
    private static final int WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;
    private static final int LIST_INSET = 16;
    private static final int CARD_INSET = 14;
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface DISPLAY = Typeface.create("sans-serif", Typeface.BOLD);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE);
    private static final DateTimeFormatter FULL_DATE = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.FRANCE);
    private static final DateTimeFormatter BUILD_DATE =
            DateTimeFormatter.ofPattern("d MMMM uuuu 'à' HH:mm", Locale.FRANCE);

    private enum Page { LIST, DETAIL, EDITOR }

    private enum OrderFilter {
        ALL(R.string.filter_all), PENDING(R.string.filter_pending),
        LATE(R.string.filter_late), RECEIVED(R.string.filter_received);

        final int label;

        OrderFilter(int label) {
            this.label = label;
        }

        boolean matches(Order order, LocalDate today) {
            return switch (this) {
                case ALL -> true;
                case PENDING -> order.receivedOn == null;
                case LATE -> order.statusOn(today) == Order.Status.LATE;
                case RECEIVED -> order.receivedOn != null;
            };
        }
    }

    private enum OrderSort {
        PRIORITY(R.string.sort_priority, null),
        NEWEST(R.string.sort_newest, Comparator.comparing((Order order) -> order.orderedOn).reversed()),
        OLDEST(R.string.sort_oldest, Comparator.comparing(order -> order.orderedOn)),
        PRICE_LOW(R.string.sort_price_low, Comparator.comparing(order -> order.priceCents,
                Comparator.nullsLast(Comparator.naturalOrder()))),
        PRICE_HIGH(R.string.sort_price_high, Comparator.comparing(order -> order.priceCents,
                Comparator.nullsLast(Comparator.reverseOrder())));

        final int label;
        final Comparator<Order> comparator;

        OrderSort(int label, Comparator<Order> comparator) {
            this.label = label;
            this.comparator = comparator;
        }
    }

    private OrderStore store;
    private SharedPreferences listPreferences;
    private OrderFilter listFilter;
    private OrderSort listSort;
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
        listPreferences = getSharedPreferences("order_list", MODE_PRIVATE);
        listFilter = listPreference("filter", OrderFilter.ALL);
        listSort = listPreference("sort", OrderSort.PRIORITY);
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
        LinearLayout controls = listControls();
        add(root, controls, 0, 8);
        LinearLayout content = scrollContent(root, true);
        try {
            List<Order> orders = store.findAll();
            if (orders.isEmpty() && listFilter == OrderFilter.ALL) {
                controls.setVisibility(View.GONE);
                showEmpty(content);
            } else {
                orders.removeIf(order -> !listFilter.matches(order, displayedDay));
                if (listSort.comparator != null) orders.sort(listSort.comparator);
                if (orders.isEmpty()) showFilteredEmpty(content);
                else for (Order order : orders) add(content, orderCard(order), 0, 8);
            }
        } catch (SQLiteException error) {
            controls.setVisibility(View.GONE);
            add(content, text(getString(R.string.load_error), 16, INK, MEDIUM), 20, 0);
            add(content, button(R.string.try_again, SURFACE, TEAL, v -> showList()), 12, 0);
        }

        LinearLayout footer = column();
        footer.setPadding(dp(20), dp(6), dp(20), dp(14));
        add(footer, button(R.string.add_order, TEAL, Color.WHITE, v -> showEditor(0, null)), 0, 0);
        add(root, footer, 0, 0);
    }

    private <T extends Enum<T>> T listPreference(String key, T fallback) {
        try {
            return Enum.valueOf(fallback.getDeclaringClass(), listPreferences.getString(key, fallback.name()));
        } catch (IllegalArgumentException | ClassCastException ignored) {
            return fallback;
        }
    }

    private LinearLayout listControls() {
        LinearLayout controls = new LinearLayout(this);
        controls.setBaselineAligned(false);
        controls.setPadding(dp(LIST_INSET), 0, dp(LIST_INSET), 0);

        Button filter = listControl(R.string.list_filter, listFilter.label, R.drawable.ic_filter,
                listFilter != OrderFilter.ALL, v -> chooseFilter());
        Button sort = listControl(R.string.list_sort,
                listSort == OrderSort.PRIORITY ? R.string.sort_priority_short : listSort.label,
                R.drawable.ic_sort, listSort != OrderSort.PRIORITY, v -> chooseSort());
        LinearLayout.LayoutParams filterParams = new LinearLayout.LayoutParams(0, MATCH, 1);
        filterParams.setMarginEnd(dp(8));
        controls.addView(filter, filterParams);
        controls.addView(sort, new LinearLayout.LayoutParams(0, MATCH, 1));
        return controls;
    }

    private Button listControl(int title, int summary, int icon, boolean active, View.OnClickListener action) {
        Button control = button(title, active ? GREEN_WASH : SURFACE, TEAL, action);
        String heading = getString(title);
        SpannableString label = new SpannableString(heading + "\n" + getString(summary));
        int start = heading.length() + 1;
        label.setSpan(new RelativeSizeSpan(.82f), start, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.setSpan(new ForegroundColorSpan(MUTED), start, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        control.setText(label);
        control.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        control.setMinHeight(dp(48));
        control.setPadding(dp(12), dp(5), dp(12), dp(5));
        control.setCompoundDrawablePadding(dp(9));
        var drawable = getDrawable(icon).mutate();
        drawable.setTint(TEAL);
        control.setCompoundDrawablesRelativeWithIntrinsicBounds(drawable, null, null, null);
        return control;
    }

    private void chooseFilter() {
        OrderFilter[] values = OrderFilter.values();
        String[] labels = Arrays.stream(values).map(value -> getString(value.label)).toArray(String[]::new);
        chooseListOption(R.string.filter_title, labels, listFilter.ordinal(), which -> selectFilter(values[which]));
    }

    private void selectFilter(OrderFilter filter) {
        listFilter = filter;
        listPreferences.edit().putString("filter", filter.name()).apply();
        showList();
    }

    private void chooseSort() {
        OrderSort[] values = OrderSort.values();
        String[] labels = Arrays.stream(values).map(value -> getString(value.label)).toArray(String[]::new);
        chooseListOption(R.string.sort_title, labels, listSort.ordinal(), which -> {
            listSort = values[which];
            listPreferences.edit().putString("sort", listSort.name()).apply();
            showList();
        });
    }

    private void chooseListOption(int title, String[] items, int selected, IntConsumer onSelect) {
        new AlertDialog.Builder(this).setTitle(title)
                .setSingleChoiceItems(items, selected, (dialog, which) -> {
                    dialog.dismiss();
                    onSelect.accept(which);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showFilteredEmpty(LinearLayout content) {
        content.setGravity(Gravity.CENTER);
        TextView message = text(getString(R.string.filter_empty), 19, INK, MEDIUM);
        message.setGravity(Gravity.CENTER);
        add(content, message, 0, 12);
        content.addView(button(R.string.filter_clear, SURFACE, TEAL, v -> selectFilter(OrderFilter.ALL)),
                new LinearLayout.LayoutParams(WRAP, WRAP));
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
        String date = SHORT_DATE.format(order.orderedOn).replace(".", "");
        long days = order.elapsedDays(displayedDay);
        String amount = order.priceCents == null ? null : Price.display(order.priceCents);
        Order.Status orderStatus = order.statusOn(displayedDay);
        StatusStyle status = statusStyle(orderStatus);
        boolean received = orderStatus == Order.Status.RECEIVED;

        LinearLayout card = column();
        card.setBackground(ripple(received ? RECEIVED_SURFACE : SURFACE, received ? RECEIVED_BORDER : LINE, 14));
        card.setPadding(dp(CARD_INSET), dp(12), dp(CARD_INSET), dp(11));

        TextView title = cardText(order.description, 18, INK, MEDIUM);
        if (amount == null) {
            add(card, title, 0, 0);
        } else {
            TextView price = text(amount, 17, INK, DISPLAY);
            price.setGravity(Gravity.END);
            price.setIncludeFontPadding(false);
            add(card, cardLine(title, price, Gravity.TOP), 0, 0);
        }

        TextView metadata = cardText(getString(R.string.order_card_metadata, date, order.merchant),
                14, MUTED, Typeface.DEFAULT);
        int shortStatus = orderStatus == Order.Status.DUE_TODAY ? R.string.status_today_short : status.label();
        View badge = received ? receiptStamp(days)
                : statusBadge(status, getString(R.string.order_card_badge, days, getString(shortStatus)));
        add(card, cardLine(metadata, badge, Gravity.CENTER_VERTICAL), 8, 0);

        String spokenDays = getResources().getQuantityString(R.plurals.elapsed_days,
                (int) Math.min(days, Integer.MAX_VALUE), days);
        String spokenAmount = amount == null ? getString(R.string.amount_missing) : amount;
        card.setContentDescription(getString(R.string.order_card_accessibility, order.description, order.merchant,
                FULL_DATE.format(order.orderedOn), spokenDays, getString(status.label()), spokenAmount));
        for (int i = 0; i < card.getChildCount(); i++) {
            card.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        card.setFocusable(true);
        card.setOnClickListener(v -> showDetail(order.id));
        return card;
    }

    private View receiptStamp(long days) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBaselineAligned(false);
        TextView elapsed = text(getString(R.string.order_days_short, days), 13, GREEN_INK, MEDIUM);
        row.addView(elapsed, new LinearLayout.LayoutParams(WRAP, WRAP));

        TextView stamp = text(getString(R.string.received_stamp), 24, GREEN_INK, DISPLAY);
        stamp.setIncludeFontPadding(false);
        stamp.setLetterSpacing(.08f);
        stamp.setPadding(dp(8), dp(2), dp(8), dp(2));
        GradientDrawable border = shape(Color.TRANSPARENT, Color.TRANSPARENT, 4);
        border.setStroke(dp(2), GREEN_INK);
        stamp.setBackground(border);
        stamp.setRotation(-9);

        FrameLayout frame = new FrameLayout(this);
        frame.setPadding(dp(4), dp(6), dp(4), dp(6));
        frame.setClipToPadding(false);
        frame.addView(stamp, new FrameLayout.LayoutParams(WRAP, WRAP));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(WRAP, WRAP);
        params.setMarginStart(dp(6));
        row.addView(frame, params);
        return row;
    }

    private LinearLayout cardLine(TextView leading, View trailing, int gravity) {
        int screenWidth = Math.min(620, getResources().getConfiguration().screenWidthDp);
        int available = dp(screenWidth - 2 * (LIST_INSET + CARD_INSET));
        int unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        trailing.measure(unspecified, unspecified);
        int trailingWidth = trailing.getMeasuredWidth();

        LinearLayout line = new LinearLayout(this);
        line.setBaselineAligned(false);
        LinearLayout.LayoutParams end = new LinearLayout.LayoutParams(WRAP, WRAP);
        if (trailingWidth + dp(12) <= available / 2) {
            line.setGravity(gravity);
            line.addView(leading, new LinearLayout.LayoutParams(0, WRAP, 1));
            end.setMarginStart(dp(12));
        } else {
            line.setOrientation(LinearLayout.VERTICAL);
            add(line, leading, 0, 0);
            end.gravity = Gravity.END;
            end.topMargin = dp(6);
        }
        line.addView(trailing, end);
        return line;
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
        detailLine(details, R.string.amount, order.priceCents == null
                ? getString(R.string.amount_missing) : Price.display(order.priceCents));
        detailLine(details, R.string.ordered_on, FULL_DATE.format(order.orderedOn));
        detailLine(details, R.string.expected_on, FULL_DATE.format(order.expectedOn));
        detailLine(details, R.string.delivery_place, order.place);
        if (order.receivedOn != null) {
            detailLine(details, R.string.received_on, FULL_DATE.format(order.receivedOn));
        }

        boolean received = order.receivedOn != null;
        add(content, button(received ? R.string.undo_received : R.string.mark_received,
                TEAL, Color.WHITE, v -> changeReception(order)), 0, 8);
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

    private record StatusStyle(int label, int color, int fill) {}

    private StatusStyle statusStyle(Order.Status status) {
        return switch (status) {
            case RECEIVED -> new StatusStyle(R.string.status_received, GREEN_INK, GREEN_WASH);
            case LATE -> new StatusStyle(R.string.status_late, RED, RED_WASH);
            case DUE_TODAY -> new StatusStyle(R.string.status_today, AMBER, AMBER_WASH);
            case ON_TIME -> new StatusStyle(R.string.status_on_time, TEAL, 0xffe6eee8);
        };
    }

    private TextView statusBadge(Order.Status status) {
        StatusStyle style = statusStyle(status);
        return statusBadge(style, getString(style.label()));
    }

    private TextView statusBadge(StatusStyle style, String label) {
        TextView badge = text(label, 13, style.color(), MEDIUM);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        badge.setIncludeFontPadding(false);
        badge.setBackground(shape(style.fill(), Color.TRANSPARENT, 20));
        return badge;
    }

    private void changeReception(Order order) {
        if (order.receivedOn != null) {
            setReceived(order.id, null);
            return;
        }
        LocalDate today = LocalDate.now();
        DatePickerDialog picker = datePicker(today, date -> {
            if (date.isBefore(order.orderedOn) || date.isAfter(LocalDate.now())) {
                notifyUser(R.string.invalid_received_date);
            } else {
                setReceived(order.id, date);
            }
        });
        picker.setTitle(R.string.received_on);
        picker.show();
    }

    private void setReceived(long id, LocalDate date) {
        try {
            store.setReceived(id, date);
            showDetail(id);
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
        int sidePadding = dp(page == Page.LIST ? LIST_INSET : 20);
        content.setPadding(sidePadding, dp(3), sidePadding, dp(16));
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

    private TextView cardText(String value, int size, int color, Typeface typeface) {
        TextView label = text(value, size, color, typeface);
        label.setIncludeFontPadding(false);
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);
        return label;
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

    private DatePickerDialog datePicker(LocalDate initial, Consumer<LocalDate> onSelect) {
        DatePickerDialog picker = new DatePickerDialog(this,
                (view, year, month, day) -> onSelect.accept(LocalDate.of(year, month + 1, day)),
                initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        picker.setButton(AlertDialog.BUTTON_POSITIVE, getString(R.string.choose), picker);
        picker.setButton(AlertDialog.BUTTON_NEGATIVE, getString(R.string.cancel),
                (dialog, which) -> dialog.cancel());
        return picker;
    }

    private final class Editor {
        private static final int TEXT_INPUT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
        private static final int MULTILINE_INPUT = TEXT_INPUT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;

        private final EditText merchant;
        private final EditText description;
        private final EditText price;
        private final EditText place;
        private final Button orderedButton;
        private final Button expectedButton;
        private final TextView error;
        private LocalDate orderedOn;
        private LocalDate expectedOn;

        Editor(LinearLayout content, Order order, Bundle draft) {
            orderedOn = order == null ? LocalDate.now() : order.orderedOn;
            expectedOn = order == null ? null : order.expectedOn;
            String merchantText = order == null ? "" : order.merchant;
            String descriptionText = order == null ? "" : order.description;
            String placeText = order == null ? "" : order.place;
            String priceText = order == null || order.priceCents == null ? "" : Price.forInput(order.priceCents);
            if (draft != null) {
                orderedOn = LocalDate.ofEpochDay(draft.getLong("ordered_on"));
                expectedOn = draft.containsKey("expected_on")
                        ? LocalDate.ofEpochDay(draft.getLong("expected_on")) : null;
                merchantText = draft.getString("merchant", "");
                descriptionText = draft.getString("description", "");
                placeText = draft.getString("place", "");
                priceText = draft.getString("price", "");
            }

            merchant = field(R.string.merchant_hint, merchantText, 160, TEXT_INPUT);
            label(content, R.string.merchant, merchant.getId(), 0);
            add(content, merchant, 4, 0);

            description = field(R.string.description_hint, descriptionText, 560, MULTILINE_INPUT);
            label(content, R.string.description, description.getId(), 14);
            add(content, description, 4, 0);

            price = field(R.string.amount_hint, priceText, 32, InputType.TYPE_CLASS_TEXT);
            price.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            label(content, R.string.amount_euros, price.getId(), 14);
            add(content, price, 4, 0);

            orderedButton = dateButton(content, R.string.ordered_on, orderedOn, date -> {
                orderedOn = date;
                updateDates();
            });
            expectedButton = dateButton(content, R.string.expected_on, expectedOn, date -> {
                expectedOn = date;
                updateDates();
            });

            place = field(R.string.delivery_place_hint, placeText, 280, MULTILINE_INPUT);
            label(content, R.string.delivery_place, place.getId(), 14);
            add(content, place, 4, 0);

            error = text("", 14, RED, MEDIUM);
            error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            error.setVisibility(View.GONE);
            add(content, error, 9, 0);
        }

        private EditText field(int hint, String value, int limit, int inputType) {
            EditText field = new EditText(MainActivity.this);
            field.setId(View.generateViewId());
            field.setInputType(inputType);
            if ((inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) field.setMaxLines(5);
            else field.setSingleLine(true);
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
                datePicker(initial, onSelect).show();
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
            draft.putString("merchant", merchant.getText().toString());
            draft.putString("description", description.getText().toString());
            draft.putString("place", place.getText().toString());
            draft.putString("price", price.getText().toString());
            draft.putLong("ordered_on", orderedOn.toEpochDay());
            if (expectedOn != null) draft.putLong("expected_on", expectedOn.toEpochDay());
            return draft;
        }

        void persist() {
            error.setVisibility(View.GONE);
            String merchantText = merchant.getText().toString().trim();
            String descriptionText = description.getText().toString().trim();
            String placeText = place.getText().toString().trim();
            if (merchantText.isEmpty()) {
                merchant.setError(getString(R.string.merchant_required));
                merchant.requestFocus();
                return;
            }
            if (descriptionText.isEmpty()) {
                description.setError(getString(R.string.description_required));
                description.requestFocus();
                return;
            }
            Long priceCents;
            try {
                priceCents = Price.parse(price.getText().toString());
            } catch (IllegalArgumentException | ArithmeticException invalidPrice) {
                price.setError(getString(R.string.invalid_amount));
                price.requestFocus();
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
                long id = store.save(orderId, merchantText, descriptionText, placeText, orderedOn, expectedOn,
                        priceCents);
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
