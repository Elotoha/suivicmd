package fr.elotoha.suivicommandes;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

final class OrderStore extends SQLiteOpenHelper {
    private static final String TABLE = "orders";
    private static final String PRICE_COLUMN = "price_cents INTEGER CHECK (price_cents >= 0)";
    private static final String[] COLUMNS = {
            "id", "merchant", "description", "place", "ordered_on", "expected_on", "received_on", "price_cents"
    };

    OrderStore(Context context) {
        super(context, "orders.db", null, 2);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE orders (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "merchant TEXT NOT NULL, description TEXT NOT NULL, place TEXT NOT NULL, "
                + "ordered_on INTEGER NOT NULL, expected_on INTEGER NOT NULL, received_on INTEGER, "
                + PRICE_COLUMN + ", CHECK (expected_on >= ordered_on))");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion == 1 && newVersion == 2) {
            db.execSQL("ALTER TABLE orders ADD COLUMN " + PRICE_COLUMN);
            return;
        }
        throw new SQLiteException("Missing orders migration from " + oldVersion + " to " + newVersion);
    }

    List<Order> findAll() {
        List<Order> orders = new ArrayList<>();
        String sort = "received_on IS NOT NULL, received_on DESC, expected_on, id DESC";
        try (Cursor cursor = getReadableDatabase().query(TABLE, COLUMNS, null, null, null, null, sort)) {
            while (cursor.moveToNext()) orders.add(read(cursor));
        }
        return orders;
    }

    Order find(long id) {
        try (Cursor cursor = getReadableDatabase().query(TABLE, COLUMNS, "id = ?", idArgs(id),
                null, null, null)) {
            return cursor.moveToFirst() ? read(cursor) : null;
        }
    }

    long save(long id, String merchant, String description, String place, LocalDate orderedOn,
              LocalDate expectedOn, Long priceCents) {
        ContentValues values = new ContentValues();
        values.put("merchant", merchant);
        values.put("description", description);
        values.put("place", place);
        values.put("ordered_on", orderedOn.toEpochDay());
        values.put("expected_on", expectedOn.toEpochDay());
        values.put("price_cents", priceCents);
        if (id == 0) return getWritableDatabase().insertOrThrow(TABLE, null, values);
        update(id, values);
        return id;
    }

    void setReceived(long id, LocalDate receivedOn) {
        ContentValues values = new ContentValues();
        if (receivedOn == null) {
            values.putNull("received_on");
        } else {
            values.put("received_on", receivedOn.toEpochDay());
        }
        update(id, values);
    }

    void delete(long id) {
        getWritableDatabase().delete(TABLE, "id = ?", idArgs(id));
    }

    private void update(long id, ContentValues values) {
        if (getWritableDatabase().update(TABLE, values, "id = ?", idArgs(id)) != 1) {
            throw new SQLiteException("Order no longer exists");
        }
    }

    private static String[] idArgs(long id) {
        return new String[] {Long.toString(id)};
    }

    private static Order read(Cursor cursor) {
        return new Order(cursor.getLong(0), cursor.getString(1), cursor.getString(2), cursor.getString(3),
                LocalDate.ofEpochDay(cursor.getLong(4)), LocalDate.ofEpochDay(cursor.getLong(5)),
                cursor.isNull(6) ? null : LocalDate.ofEpochDay(cursor.getLong(6)),
                cursor.isNull(7) ? null : cursor.getLong(7));
    }
}
