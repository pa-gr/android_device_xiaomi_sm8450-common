/*
 * SPDX-FileCopyrightText: The Linux Foundation. All rights reserved.
 * SPDX-FileCopyrightText: The CyanogenMod Project.
 * SPDX-FileCopyrightText: The LineageOS Project.
 * SPDX-FileCopyrightText: The Android Open Source Project.
 * SPDX-FileCopyrightText: Paranoid Android.
 * SPDX-License-Identifier: Apache-2.0
 */

#include <cstdlib>
#include <string>
#include <vector>

#define _REALLY_INCLUDE_SYS__SYSTEM_PROPERTIES_H_
#include <sys/_system_properties.h>
#include <android-base/properties.h>

#include "property_service.h"
#include "vendor_init.h"

#include <libinit_variant.h>

using android::base::GetProperty;
using std::string;

// List of partitions to override props
static const string source_partitions[] = {
    "", "bootimage.", "odm.", "product.", "system.",
    "system_ext.", "vendor.", "vendor_dlkm."
};

void property_override(char const prop[], char const value[]) {
    auto pi = (prop_info*) __system_property_find(prop);

    if (pi != nullptr)
        __system_property_update(pi, value, strlen(value));
    else
        __system_property_add(prop, strlen(prop), value, strlen(value));
}

void set_ro_build_prop(const string &prop, const string &value) {
    string prop_name;

    for (const string &source : source_partitions) {
        prop_name = "ro.product." + source + prop;
        property_override(prop_name.c_str(), value.c_str());
    }
}

void set_variant_props(const variant_info_t variant) {
    set_ro_build_prop("brand", variant.brand);
    set_ro_build_prop("device", variant.device);
    set_ro_build_prop("model", variant.model);
    set_ro_build_prop("name", variant.name);
    set_ro_build_prop("marketname", variant.marketname);
    property_override("ro.product.board", variant.device.c_str());
    property_override("ro.product.mod_device", variant.mod_device.c_str());
    property_override("bluetooth.device.default_name", variant.marketname.c_str());
}

void search_set_variant_props(const std::vector<variant_info_t> variants) {
    string hwc = GetProperty("ro.boot.hwc", "");

    for (const auto& variant : variants) {
        if (variant.hwc == hwc) {
            set_variant_props(variant);
            break;
        }
    }
}
