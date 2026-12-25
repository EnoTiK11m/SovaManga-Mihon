import argparse
from pathlib import Path
import os
import subprocess

parser = argparse.ArgumentParser(description="Run offline checks against a compiled SovaManga extension.")
parser.add_argument("work_dir", type=Path)
parser.add_argument("sdk", type=Path)
parser.add_argument("--upstream", type=Path)
args = parser.parse_args()
root = args.work_dir.resolve()
sdk = args.sdk.resolve()
repository = args.upstream.resolve() if args.upstream else root / "upstream"
cache = root / "gradle-user/caches/modules-2/files-2.1"
java = Path(os.environ["JAVA_HOME"]) / "bin/java.exe"
work = Path(__file__).parent
host = work.parent / ".build/smoke-host"
host.mkdir(parents=True, exist_ok=True)


def jar(pattern):
    match, = cache.glob(pattern)
    return match


compiler = [
    jar("org.jetbrains.kotlin/kotlin-compiler-embeddable/2.4.10/*/*.jar"),
    jar("org.jetbrains.kotlin/kotlin-daemon-embeddable/2.4.10/*/*.jar"),
    jar("org.jetbrains.kotlin/kotlin-stdlib/2.4.10/*/*.jar"),
    jar("org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm/1.8.0/*/*.jar"),
    jar("org.jetbrains/annotations/23.0.0/*/*.jar"),
    jar("org.jetbrains.kotlin/kotlin-reflect/1.6.10/*/*.jar"),
    jar("org.jetbrains.kotlin/kotlin-build-tools-api/2.4.10/*/*.jar"),
]
classpath = [compiler[2], compiler[4]]
for pattern in (
    "org.jsoup/jsoup/1.22.2/*/*.jar",
    "org.jetbrains.kotlinx/*-jvm/1.11.0/*/*.jar",
    "com.squareup.okhttp3/okhttp-jvm/5.4.0/*/*.jar",
    "com.squareup.okhttp3/okhttp-brotli/5.4.0/*/*.jar",
    "com.squareup.okhttp3/okhttp-zstd/5.4.0/*/*.jar",
    "com.squareup.okio/okio-jvm/3.17.0/*/*.jar",
    "com.squareup.zstd/*-jvm/*/*/*.jar",
    "org.brotli/dec/0.1.2/*/*.jar",
    "org.jspecify/jspecify/1.0.1/*/*.jar",
    "com.github.null2264.injekt/*/*/*/*.jar",
):
    classpath.extend(cache.glob(pattern))

for project in ("stub", "core", "lib/i18n", "lib-multisrc/madara", "src/ru/sovamanga"):
    classpath.append(repository / project / "build/intermediates/built_in_kotlinc/release/compileReleaseKotlin/classes")
classpath.extend([repository / "lib-multisrc/madara", sdk / "platforms/android-37.0/android.jar"])

# The Android API stubs deliberately throw in their constructors. Replace the host services
# on the test classpath only, while running the original compiled extension and template.
original = (repository / "stub/src/main/java/eu/kanade/tachiyomi/source/online/HttpSource.kt").read_text(encoding="utf-8")
for before, after in (
    ('protected val network: NetworkHelper = throw Exception("Stub!")', "protected val network = NetworkHelper()"),
    ('override val id: Long = throw Exception("Stub!")', "override val id: Long get() = 0L"),
    ('val headers: Headers = throw Exception("Stub!")', "val headers: Headers by lazy { headersBuilder().build() }"),
    ('open val client: OkHttpClient = throw Exception("Stub!")', "open val client: OkHttpClient get() = network.client"),
    ('open fun headersBuilder(): Headers.Builder = throw Exception("Stub!")', "open fun headersBuilder(): Headers.Builder = Headers.Builder()"),
):
    assert before in original
    original = original.replace(before, after)
(host / "HttpSource.kt").write_text(original, encoding="utf-8")
(host / "NetworkHelper.kt").write_text(
    "package eu.kanade.tachiyomi.network\nclass NetworkHelper { val client = fixture.Fixtures.client() }\n",
    encoding="utf-8",
)


def run(arguments):
    arg_file = host / "java.args"
    arg_file.write_text("\n".join('"' + str(arg).replace("\\", "/") + '"' for arg in arguments), encoding="utf-8")
    subprocess.run([java, "@" + str(arg_file)], check=True)


compiled = host / "classes"
run([
    "-cp", os.pathsep.join(map(str, compiler)), "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
    "-no-stdlib", "-no-reflect", "-classpath", os.pathsep.join(map(str, classpath)),
    "-d", compiled, work / "SovaSmoke.kt", host / "HttpSource.kt", host / "NetworkHelper.kt",
])
run(["-cp", os.pathsep.join(map(str, [compiled, *classpath])), "fixture.SovaSmokeKt"])
