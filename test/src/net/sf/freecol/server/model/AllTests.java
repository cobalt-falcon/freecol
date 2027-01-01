/**
 *  Copyright (C) 2002-2021  The FreeCol Team
 *
 *  This file is part of FreeCol.
 *
 *  FreeCol is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  FreeCol is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with FreeCol.  If not, see <http://www.gnu.org/licenses/>.
 */

package net.sf.freecol.server.model;

import junit.framework.Test;
import junit.framework.TestSuite;


public class AllTests {

    public static Test suite() {
        TestSuite suite = new TestSuite("Test for net.sf.freecol.server.model");
        //$JUnit-BEGIN$
        suite.addTestSuite(ServerBuildingTest.class);
        suite.addTestSuite(RoadNetworkTest.class);
        suite.addTestSuite(ServerColonyTest.class);
        suite.addTestSuite(ServerFortTest.class);
        suite.addTestSuite(SuccessionTest.class);
        suite.addTestSuite(PlunderTest.class);
        suite.addTestSuite(NativeLifeTest.class);
        suite.addTestSuite(NativeAngerTest.class);
        suite.addTestSuite(NativeRelationsTest.class);
        suite.addTestSuite(NativeMoodTest.class);
        suite.addTestSuite(NativeRefugeesTest.class);
        suite.addTestSuite(NativeCharacterTest.class);
        suite.addTestSuite(NativeKnowledgeTest.class);
        suite.addTestSuite(NativeDiplomacyTest.class);
        suite.addTestSuite(NativeStrategyTest.class);
        suite.addTestSuite(NativeRivalryTest.class);
        suite.addTestSuite(NativePlayTest.class);
        suite.addTestSuite(NativeTradeTest.class);
        suite.addTestSuite(NativeQuestionTest.class);
        suite.addTestSuite(NativeHotheadsTest.class);
        suite.addTestSuite(NativeHelpTest.class);
        suite.addTestSuite(TradeTalkTest.class);
        suite.addTestSuite(EventScreenTest.class);
        suite.addTestSuite(LostCityExplorationTest.class);
        suite.addTestSuite(ServerIndianSettlementTest.class);
        suite.addTestSuite(ServerPlayerTest.class);
        suite.addTestSuite(IndependentStartTest.class);
        suite.addTestSuite(ServerUnitTest.class);
        suite.addTestSuite(DiplomacyTest.class);
        suite.addTestSuite(DebugBuildingTest.class);
        suite.addTestSuite(OwnerBuildingsTest.class);
        suite.addTestSuite(SettlementNamesTest.class);
        suite.addTestSuite(TreasureTest.class);
        suite.addTestSuite(LedgerTest.class);
        suite.addTestSuite(IndependenceOddsTest.class);
        //$JUnit-END$
        return suite;
    }
}
