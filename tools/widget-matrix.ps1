<#
.SYNOPSIS
  组件渲染体检：把桌面组件在「多种尺寸 × 字体缩放 × 深浅色」下批量截图，供人工/模型一次性比对。

.DESCRIPTION
  逐组写入预览尺寸（shared_prefs 里的 lastW/lastH）、设置系统 font_scale 与夜间模式，
  打开 App 首页 →「样式」→ 截屏。产物在 build\matrix\ 下，最后可选拼一张九宫格。

.EXAMPLE
  pwsh tools\widget-matrix.ps1
  pwsh tools\widget-matrix.ps1 -Adb "D:\Dev\Android\Sdk\platform-tools\adb.exe" -Sponsor "540,700"
#>
param(
    [string]$Adb = "D:\Dev\Android\Sdk\platform-tools\adb.exe",
    [string]$Pkg = "com.aliboder.classwidget",
    [string]$Sponsor = "860,240"   # 首页右上「样式」按钮的坐标（1080×2400 下有效）
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$out = Join-Path $root "build\matrix"
New-Item -ItemType Directory -Force -Path $out | Out-Null

# 尺寸 = 桌面实测 dp；font = 系统字体缩放；night = 深色
$cases = @(
    @{ name = "phone-324x420";     w = 324; h = 420; font = 1.0; night = "no"  },
    @{ name = "phone-bigfont";     w = 324; h = 420; font = 1.8; night = "no"  },
    @{ name = "tablet-600x520";    w = 600; h = 520; font = 1.0; night = "no"  },
    @{ name = "tablet-wide-dark";  w = 777; h = 376; font = 1.0; night = "yes" }
)

foreach ($c in $cases) {
    $prefs = @"
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <int name="alpha" value="100" />
    <int name="rootRadius" value="24" />
    <int name="font" value="100" />
    <boolean name="upcoming" value="true" />
    <int name="lastW" value="$($c.w)" />
    <int name="lastH" value="$($c.h)" />
</map>
"@
    $tmp = Join-Path $env:TEMP "widget_style.xml"
    $prefs | Set-Content -Encoding UTF8 $tmp

    & $Adb push $tmp /data/local/tmp/widget_style.xml | Out-Null
    & $Adb shell settings put system font_scale $($c.font)
    & $Adb shell cmd uimode night $($c.night)
    & $Adb shell "run-as $Pkg cp /data/local/tmp/widget_style.xml /data/data/$Pkg/shared_prefs/widget_style.xml"
    & $Adb shell am force-stop $Pkg
    & $Adb shell am start -n "$Pkg/.ui.timeline.TimelineActivity" | Out-Null
    Start-Sleep -Seconds 4
    & $Adb shell input tap ($Sponsor -split ",")[0] ($Sponsor -split ",")[1]
    Start-Sleep -Seconds 4
    & $Adb exec-out screencap -p > (Join-Path $out "$($c.name).png")
    Write-Host "✓ $($c.name)"
}

& $Adb shell settings put system font_scale 1.0
& $Adb shell cmd uimode night no
Write-Host "截图在 $out"
