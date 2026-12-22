#!/system/bin/sh
# Start only the private Android service. No activity is brought to the foreground.
export PATH=/system/bin:/system/xbin:/vendor/bin
while [ "$(getprop sys.boot_completed)" != "1" ]; do sleep 2; done
sleep 3
am startservice -n com.gornyalex.climate/.MemoryService
