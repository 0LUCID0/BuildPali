"""Regression tests (positive violations and Minecraft-exempt clean fixtures) for tools/audit/bp_audit.py."""

from __future__ import annotations

import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import bp_audit  # noqa: E402


class BpAuditRegressionTests(unittest.TestCase):
    def _audit_files(self, files: dict[str, str], **kwargs) -> dict:
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            for rel, content in files.items():
                p = root / rel
                p.parent.mkdir(parents=True, exist_ok=True)
                p.write_text(content, encoding="utf-8")
            roots = sorted({rel.split("/")[0] for rel in files})
            return bp_audit.run_audit(root=root, roots=roots, **kwargs)

    def _rules(self, report: dict) -> set[str]:
        return {f["rule_id"] for f in report["findings"]}

    def test_blocking_future_and_sleep_detected_while_optional_get_exempt(self) -> None:
        bad = {
            "core/mod-fabric-1_21_1/src/main/java/dev/buildpali/ServerHandler.java": """
            package dev.buildpali;
            import java.util.concurrent.CompletableFuture;
            class ServerHandler {
                void handle(CompletableFuture<String> chunkFuture) throws Exception {
                    chunkFuture.join();
                    Thread.sleep(50);
                }
            }
            """
        }
        good = {
            "core/mod-fabric-1_21_1/src/main/java/dev/buildpali/SafeHandler.java": """
            package dev.buildpali;
            import java.util.Optional;
            class SafeHandler {
                String read(Optional<String> opt) {
                    return opt.isPresent() ? opt.get() : String.join(",", "a", "b");
                }
            }
            """
        }
        self.assertIn("MC-THREAD-01", self._rules(self._audit_files(bad)))
        self.assertNotIn("MC-THREAD-01", self._rules(self._audit_files(good)))

    def test_fire_and_forget_completable_future(self) -> None:
        bad = {
            "core/logic/src/main/java/dev/buildpali/Job.java": """
            package dev.buildpali;
            import java.util.concurrent.CompletableFuture;
            class Job {
                void go() { CompletableFuture.runAsync(() -> {}); }
            }
            """
        }
        good = {
            "core/logic/src/main/java/dev/buildpali/Job.java": """
            package dev.buildpali;
            import java.util.concurrent.CompletableFuture;
            class Job {
                void go() { CompletableFuture.runAsync(() -> {}).exceptionally(t -> null); }
            }
            """
        }
        self.assertIn("MC-THREAD-02", self._rules(self._audit_files(bad)))
        self.assertNotIn("MC-THREAD-02", self._rules(self._audit_files(good)))

    def test_threadlocal_and_executor_lifecycle(self) -> None:
        bad = {
            "core/logic/src/main/java/dev/buildpali/Leak.java": """
            package dev.buildpali;
            import java.util.concurrent.Executors;
            class Leak {
                private static final ThreadLocal<String> TL = new ThreadLocal<>();
                void init() { Executors.newFixedThreadPool(2); TL.set("x"); }
            }
            """
        }
        good = {
            "core/logic/src/main/java/dev/buildpali/Clean.java": """
            package dev.buildpali;
            import java.util.concurrent.*;
            class Clean {
                private static final ThreadLocal<String> TL = new ThreadLocal<>();
                private final ExecutorService exec = Executors.newSingleThreadExecutor();
                void close() { TL.remove(); exec.shutdown(); }
            }
            """
        }
        bad_rules = self._rules(self._audit_files(bad))
        self.assertIn("MC-THREAD-03", bad_rules)
        self.assertIn("MC-THREAD-04", bad_rules)
        good_rules = self._rules(self._audit_files(good))
        self.assertNotIn("MC-THREAD-03", good_rules)
        self.assertNotIn("MC-THREAD-04", good_rules)

    def test_world_height_and_negative_chunk_math(self) -> None:
        bad = {
            "core/logic/src/main/java/dev/buildpali/WorldMath.java": """
            package dev.buildpali;
            class WorldMath {
                int chunkX(int x, int y) {
                    if (y > 255) return 0;
                    return x / 16;
                }
            }
            """
        }
        good = {
            "core/logic/src/main/java/dev/buildpali/WorldMath.java": """
            package dev.buildpali;
            class WorldMath {
                int chunkX(int x, int y, int topY) {
                    if (y >= topY) return 0;
                    return x >> 4;
                }
            }
            """
        }
        bad_rules = self._rules(self._audit_files(bad))
        self.assertIn("MC-WORLD-01", bad_rules)
        self.assertIn("MC-WORLD-02", bad_rules)
        good_rules = self._rules(self._audit_files(good))
        self.assertNotIn("MC-WORLD-01", good_rules)
        self.assertNotIn("MC-WORLD-02", good_rules)

    def test_mutable_blockpos_leak_and_static_world_leak(self) -> None:
        bad = {
            "core/mod-fabric-1_21_1/src/main/java/dev/buildpali/Leaky.java": """
            package dev.buildpali;
            import java.util.List;
            class Leaky {
                private static ServerWorld lastWorld;
                void collect(List<Object> out) {
                    BlockPos.Mutable m = new BlockPos.Mutable();
                    out.add(m);
                }
            }
            """
        }
        good = {
            "core/mod-fabric-1_21_1/src/main/java/dev/buildpali/Safe.java": """
            package dev.buildpali;
            import java.lang.ref.WeakReference;
            import java.util.List;
            class Safe {
                private static WeakReference<ServerWorld> lastWorld;
                void collect(List<Object> out) {
                    BlockPos.Mutable m = new BlockPos.Mutable();
                    out.add(m.toImmutable());
                }
            }
            """
        }
        bad_rules = self._rules(self._audit_files(bad))
        self.assertIn("MC-LIFE-01", bad_rules)
        self.assertIn("MC-WORLD-03", bad_rules)
        good_rules = self._rules(self._audit_files(good))
        self.assertNotIn("MC-LIFE-01", good_rules)
        self.assertNotIn("MC-WORLD-03", good_rules)

    def test_mixin_missing_cancellable_and_redirect(self) -> None:
        bad = {
            "core/mod-fabric-1_21_1/src/main/java/dev/buildpali/BadMixin.java": """
            package dev.buildpali;
            @Mixin(Object.class)
            class BadMixin {
                @Inject(method = "foo", at = @At("HEAD"))
                void onFoo(CallbackInfo ci) { ci.cancel(); }
                @Redirect(method = "bar", at = @At("HEAD"))
                void onBar() {}
            }
            """
        }
        good = {
            "core/mod-fabric-1_21_1/src/main/java/dev/buildpali/GoodMixin.java": """
            package dev.buildpali;
            @Mixin(Object.class)
            class GoodMixin {
                @Inject(method = "foo", at = @At("HEAD"), cancellable = true)
                void onFoo(CallbackInfo ci) { ci.cancel(); }
            }
            """
        }
        self.assertIn("MC-MIXIN-01", self._rules(self._audit_files(bad)))
        self.assertNotIn("MC-MIXIN-01", self._rules(self._audit_files(good)))

    def test_volume_overflow_client_import_and_deep_rules(self) -> None:
        files = {
            "api/src/main/java/dev/buildpali/api/Leak.java": """
            package dev.buildpali.api;
            import net.minecraft.world.World;
            class Leak {}
            """,
            "core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/a/A.java": """
            package dev.buildpali.core.a;
            import dev.buildpali.core.b.B;
            import dev.buildpali.api.world.Block;
            import java.util.*;
            class A {
                private static final Map<UUID, String> PLAYERS = new HashMap<>();
                HashMap<Block, Integer> counts = new HashMap<>();
                long vol(int dx, int dy, int dz) { PLAYERS.put(UUID.randomUUID(), "x"); return dx * dy * dz; }
            }
            """,
            "core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/b/B.java": """
            package dev.buildpali.core.b;
            import dev.buildpali.core.a.A;
            import net.minecraft.client.MinecraftClient;
            class B {
                String read(PacketByteBuf buf) { return buf.readString(); }
            }
            """,
        }
        rep = self._audit_files(files)
        rules = self._rules(rep)
        for expected in ("BP-ARCH-01", "BP-ARCH-02", "BP-PIPE-03", "BP-PIPE-04", "BP-LIFE-03", "MC-NET-01", "MC-NET-02"):
            self.assertIn(expected, rules, f"Expected {expected} in {rules}")

    def test_baseline_and_rule_toggle(self) -> None:
        files = {
            "core/logic/src/main/java/dev/buildpali/X.java": """
            package dev.buildpali;
            class X { void f() { try { int a = 1; } catch (Exception e) {} } }
            """
        }
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            p = root / "core/logic/src/main/java/dev/buildpali/X.java"
            p.parent.mkdir(parents=True)
            p.write_text(next(iter(files.values())), encoding="utf-8")
            r1 = bp_audit.run_audit(root=root, roots=["core"])
            self.assertEqual(r1["summary"]["new_findings"], 1)
            bp = root / "baseline.json"
            bp.write_text(json.dumps({"fingerprints": [f["fingerprint"] for f in r1["findings"]]}), encoding="utf-8")
            r2 = bp_audit.run_audit(root=root, roots=["core"], baseline_path=bp)
            self.assertEqual(r2["summary"]["new_findings"], 0)
            self.assertEqual(r2["summary"]["baseline_findings"], 1)
            r3 = bp_audit.run_audit(root=root, roots=["core"], disable={"BP-ERR-01"})
            self.assertEqual(r3["summary"]["total_findings"], 0)

    def test_world_get_height_vs_top_y_and_duplicate_fqn(self) -> None:
        files = {
            "core/mod-fabric-1_21_1/src/main/java/dev/buildpali/Bounds.java": """
            package dev.buildpali;
            class Bounds {
                boolean ok(ServerWorld mcWorld, BlockPos pos) {
                    return pos.getY() >= mcWorld.getBottomY() && pos.getY() < mcWorld.getHeight();
                }
            }
            """,
            "ai/logic/src/main/java/dev/buildpali/ai/Dup.java": "package dev.buildpali.ai; public class Dup {}",
            "ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/Dup.java": "package dev.buildpali.ai; public class Dup {}",
        }
        rules = self._rules(self._audit_files(files))
        self.assertIn("MC-WORLD-04", rules)
        self.assertIn("BP-DUP-01", rules)


if __name__ == "__main__":
    unittest.main()
