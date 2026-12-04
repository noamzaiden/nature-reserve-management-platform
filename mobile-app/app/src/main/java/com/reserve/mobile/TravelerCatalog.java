package com.reserve.mobile;

import android.graphics.Color;

import java.util.Locale;

// Labels, icons, and colors shared by every traveler screen
final class TravelerCatalog {

    static final int COLOR_HIGH = Color.parseColor("#C8281E");
    static final int COLOR_MEDIUM = Color.parseColor("#C26A06");
    static final int COLOR_LOW = Color.parseColor("#2563A8");
    static final int COLOR_PLACE = Color.parseColor("#17624A");
    static final int COLOR_STATUS_OPEN = Color.parseColor("#B45309");
    static final int COLOR_STATUS_IN_PROGRESS = Color.parseColor("#1D4ED8");
    static final int COLOR_STATUS_HANDLED = Color.parseColor("#17803D");

    static final class AlertType {
        final String code;
        final int labelRes;
        final int iconRes;

        AlertType(String code, int labelRes, int iconRes) {
            this.code = code;
            this.labelRes = labelRes;
            this.iconRes = iconRes;
        }
    }

    static final class Essential {
        final String key;
        final int labelRes;
        final int iconRes;

        Essential(String key, int labelRes, int iconRes) {
            this.key = key;
            this.labelRes = labelRes;
            this.iconRes = iconRes;
        }
    }

    // same order as the report_types string array
    static final AlertType[] ALERT_TYPES = {
            new AlertType("FIRE", R.string.type_fire, R.drawable.ic_fire),
            new AlertType("BLOCKAGE", R.string.type_blockage, R.drawable.ic_block),
            new AlertType("FLOOD", R.string.type_flood, R.drawable.ic_flood),
            new AlertType("ROCKFALL", R.string.type_rockfall, R.drawable.ic_rockfall),
            new AlertType("MEDICAL", R.string.type_medical, R.drawable.ic_medical),
            new AlertType("WILDLIFE", R.string.type_wildlife, R.drawable.ic_wildlife),
            new AlertType("DAMAGED_FACILITY", R.string.type_facility, R.drawable.ic_facility),
            new AlertType("POLLUTION", R.string.type_pollution, R.drawable.ic_pollution),
            new AlertType("VANDALISM", R.string.type_vandalism, R.drawable.ic_flag),
            new AlertType("OTHER", R.string.type_other, R.drawable.ic_info)
    };

    // most useful first when someone is out on a trail
    static final Essential[] ESSENTIALS = {
            new Essential("water", R.string.essential_water, R.drawable.ic_water),
            new Essential("restroom", R.string.essential_restroom, R.drawable.ic_restroom),
            new Essential("first_aid", R.string.essential_first_aid, R.drawable.ic_medical),
            new Essential("exit", R.string.essential_exit, R.drawable.ic_exit),
            new Essential("entrance", R.string.essential_entrance, R.drawable.ic_entrance),
            new Essential("parking", R.string.essential_parking, R.drawable.ic_parking),
            new Essential("ranger", R.string.essential_ranger, R.drawable.ic_ranger),
            new Essential("info", R.string.essential_info, R.drawable.ic_info),
            new Essential("viewpoint", R.string.essential_viewpoint, R.drawable.ic_viewpoint),
            new Essential("picnic", R.string.essential_picnic, R.drawable.ic_picnic)
    };

    private TravelerCatalog() {
    }

    static AlertType alertType(String code) {
        for (AlertType type : ALERT_TYPES) {
            if (type.code.equalsIgnoreCase(code)) {
                return type;
            }
        }
        return ALERT_TYPES[ALERT_TYPES.length - 1];
    }

    static int levelColor(String priority) {
        if ("HIGH".equalsIgnoreCase(priority)) {
            return COLOR_HIGH;
        }
        return "MEDIUM".equalsIgnoreCase(priority) ? COLOR_MEDIUM : COLOR_LOW;
    }

    static int levelLabel(String priority) {
        if ("HIGH".equalsIgnoreCase(priority)) {
            return R.string.level_high;
        }
        return "MEDIUM".equalsIgnoreCase(priority) ? R.string.level_medium : R.string.level_low;
    }

    // travelers see only how far a report got, never who is handling it
    static int statusLabel(String status) {
        if ("CLOSED".equalsIgnoreCase(status)) {
            return R.string.report_status_handled;
        }
        return "IN_PROGRESS".equalsIgnoreCase(status) ? R.string.report_status_in_progress : R.string.report_status_open;
    }

    static int statusColor(String status) {
        if ("CLOSED".equalsIgnoreCase(status)) {
            return COLOR_STATUS_HANDLED;
        }
        return "IN_PROGRESS".equalsIgnoreCase(status) ? COLOR_STATUS_IN_PROGRESS : COLOR_STATUS_OPEN;
    }

    static int levelRank(String priority) {
        if ("HIGH".equalsIgnoreCase(priority)) {
            return 0;
        }
        return "MEDIUM".equalsIgnoreCase(priority) ? 1 : 2;
    }

    static String essentialKey(String placeType) {
        String type = placeType == null ? "" : placeType.trim().toLowerCase(Locale.US);
        if (type.contains("water")) {
            return "water";
        }
        if (type.contains("toilet") || type.contains("restroom") || type.contains("bathroom") || type.equals("wc")) {
            return "restroom";
        }
        if (type.contains("first aid") || type.contains("medical")) {
            return "first_aid";
        }
        if (type.contains("exit")) {
            return "exit";
        }
        if (type.contains("entrance")) {
            return "entrance";
        }
        if (type.contains("parking")) {
            return "parking";
        }
        if (type.contains("ranger")) {
            return "ranger";
        }
        if (type.contains("information") || type.contains("info")) {
            return "info";
        }
        if (type.contains("view") || type.contains("lookout")) {
            return "viewpoint";
        }
        if (type.contains("picnic")) {
            return "picnic";
        }
        return "";
    }

    static int placeIcon(String placeType) {
        String key = essentialKey(placeType);
        for (Essential essential : ESSENTIALS) {
            if (essential.key.equals(key)) {
                return essential.iconRes;
            }
        }
        return R.drawable.ic_place;
    }
}
