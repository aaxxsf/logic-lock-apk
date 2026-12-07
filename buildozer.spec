[app]

title = Logic Lock
package.name = logiclock
package.domain = org.mahmoud

source.dir = .
source.include_exts = py,png,jpg,kv,atlas

version = 1.0
requirements = python3,kivy

orientation = portrait

android.permissions = INTERNET,VIBRATE
android.api = 33
android.minapi = 21
android.ndk = 25c
p4a.branch = master

[buildozer]
log_level = 2
warn_on_root = 1
