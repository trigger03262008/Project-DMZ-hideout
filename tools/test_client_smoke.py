#!/usr/bin/env python3
import unittest
from verify_client_smoke import evaluate, PASS, FAIL, GUI_PASS, WORLD_PASS

class CheckpointTest(unittest.TestCase):
    def test_success(self):
        self.assertTrue(evaluate(PASS+"\n"+GUI_PASS+"\n"+WORLD_PASS,0))
    def test_missing_world(self):
        self.assertFalse(evaluate(PASS+"\n"+GUI_PASS,0))
    def test_missing_gui(self):
        self.assertFalse(evaluate(PASS,0))
    def test_missing(self):
        self.assertFalse(evaluate("BUILD SUCCESSFUL",0))
    def test_nonzero(self):
        self.assertFalse(evaluate(PASS+"\n"+GUI_PASS+"\n"+WORLD_PASS,124))
    def test_failure(self):
        self.assertFalse(evaluate(PASS+"\n"+GUI_PASS+"\n"+WORLD_PASS+"\n"+FAIL,0))

if __name__=="__main__":
    unittest.main()
