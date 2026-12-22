"""Launcher contracts; never start/stop real containers or change application data."""
import contextlib
import csv
import io
import importlib.util
import json
import os
from pathlib import Path
import socket
import subprocess
import unittest
from unittest.mock import patch
import launch

spec = importlib.util.spec_from_file_location("wait_for_app", Path(__file__).with_name("wait-for-app.py"))
readiness = importlib.util.module_from_spec(spec)
spec.loader.exec_module(readiness)


class BrowserLaunchTest(unittest.TestCase):
    def test_fixed_ports_and_application_arguments(self):
        for app, port in (("editor", 6080), ("game", 6081)):
            forwarded = ["--locale", "nl", "--mod", "/workspace/a mod"]
            command = launch.run_arguments(app, port, "1600x1000", Path("/state"), "image:test", forwarded,
                                           root=Path("/project with spaces"))
            self.assertEqual("127.0.0.1:{}:6080".format(port), command[command.index("--publish")+1])
            self.assertEqual(["image:test", app, *forwarded], command[-len(forwarded)-2:])
            self.assertIn("--user", command)

    def test_mount_paths_preserve_commas_spaces_and_windows_drives(self):
        for source in (r"C:\Games\FreeCol source, local", "/home/me/a project, local"):
            fields = next(csv.reader([launch.mount(source, "/workspace")]))
            self.assertEqual(["type=bind", "source="+source, "target=/workspace"], fields)

    def test_container_names_are_separate_and_project_scoped(self):
        root = Path("/project")
        self.assertNotEqual(launch.container_name("editor", root), launch.container_name("game", root))
        self.assertNotEqual(launch.container_name("editor", root), launch.container_name("editor", Path("/other")))

    def test_foreign_container_is_never_reused_or_removed(self):
        result = subprocess.CompletedProcess([], 0, json.dumps([{"Config":{"Labels":{launch.LABEL:"other"}}}]), "")
        with patch.object(launch, "docker", return_value=result):
            with self.assertRaisesRegex(launch.LaunchError, "not owned"):
                launch.inspect_session("foreign", "editor")

    def test_status_uses_actual_localhost_port(self):
        info={"NetworkSettings":{"Ports":{"6080/tcp":[{"HostIp":"127.0.0.1","HostPort":"6090"}]}}}
        self.assertEqual(6090,launch.published_port(info))
        with self.assertRaises(launch.LaunchError):
            launch.published_port({"NetworkSettings":{"Ports":{"6080/tcp":[{"HostIp":"0.0.0.0","HostPort":"6080"}]}}})

    def test_invalid_port_or_size_never_runs_docker(self):
        with patch.object(launch, "docker") as docker:
            for arguments in (["editor","--port","80"],["game","--port","65536"],["editor","--size","800x500"]):
                with self.assertRaises(launch.LaunchError):
                    launch.main(arguments)
            docker.assert_not_called()

    def test_occupied_port_is_reported(self):
        with socket.socket() as sock:
            sock.bind(("127.0.0.1",0));sock.listen(1)
            with self.assertRaisesRegex(launch.LaunchError,"already in use"):
                launch.check_port(sock.getsockname()[1])

    def test_stop_only_targets_owned_named_session_and_keeps_saved_files(self):
        result=subprocess.CompletedProcess([],0,"linux\n","")
        with patch.object(launch,"docker",return_value=result) as docker, \
             patch.object(launch,"inspect_session",return_value={"State":{"Running":True}}), \
             patch.object(launch.shutil,"which",return_value="docker"),contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(0,launch.main(["editor","--stop"]))
        calls=[call.args for call in docker.call_args_list]
        self.assertIn(("stop","--time","15",launch.container_name("editor")),calls)
        self.assertIn(("rm",launch.container_name("editor")),calls)
        self.assertFalse(any("volume" in call or "--volumes" in call for call in calls))

    def test_shell_scripts_have_portable_line_endings(self):
        for name in ("HeraldryEditorBrowser.sh","FreeColBrowser.sh","packaging/browser/start-session.sh"):
            self.assertNotIn(b"\r",(launch.ROOT/name).read_bytes())

    def test_readiness_requires_visible_main_window_owned_by_java(self):
        outputs = ["_NET_CLIENT_LIST(WINDOW): window id # 0x123",
                   '_NET_WM_PID(CARDINAL) = 42\nWM_NAME(STRING) = "Heraldry Editor"',
                   'Width: 1198\nHeight: 795\nMap State: IsViewable']
        with patch.object(readiness, "query", side_effect=outputs):
            self.assertEqual("Heraldry Editor", readiness.visible_window(42)["title"])
        outputs[1] = '_NET_WM_PID(CARDINAL) = 99'
        with patch.object(readiness, "query", side_effect=outputs):
            self.assertIsNone(readiness.visible_window(42))

    def test_hidden_or_bootstrap_window_is_not_ready(self):
        for geometry in ('Width: 1\nHeight: 1\nMap State: IsViewable',
                         'Width: 1198\nHeight: 795\nMap State: IsUnMapped'):
            with patch.object(readiness, "query", side_effect=["0x123", '_NET_WM_PID(CARDINAL) = 42', geometry]):
                self.assertIsNone(readiness.visible_window(42))

    def test_java_failure_before_visible_window_is_reported(self):
        with patch.object(readiness.sys, "argv", ["wait-for-app.py", "42", "/unused/session.json", "game"]), \
             patch.object(readiness.os, "kill", side_effect=ProcessLookupError), \
             contextlib.redirect_stderr(io.StringIO()) as errors:
            self.assertEqual(1, readiness.main())
        self.assertIn("Java exited", errors.getvalue())


if __name__ == "__main__":
    unittest.main()
